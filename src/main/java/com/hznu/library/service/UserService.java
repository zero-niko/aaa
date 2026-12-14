package com.hznu.library.service;

import com.hznu.library.dao.UserDao;
import com.hznu.library.dao.impl.UserDaoImpl;
import com.hznu.library.entity.Reader;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.util.PasswordUtil;

import java.util.List;

/**
 * 用户业务：登录、注册、改密、检索、启停用。
 * 事务边界不在这一层——这些都是单条或两条互不依赖的写操作。
 */
public class UserService {

    private final UserDao userDao = new UserDaoImpl();

    /**
     * 登录。任何一步失败都统一提示"用户名或密码错误"，
     * 不区分"用户不存在"与"密码错误"，避免被用来探测账号。
     */
    public User login(String username, String rawPassword) {
        if (username == null || username.isBlank() || rawPassword == null || rawPassword.isEmpty()) {
            throw new BizException("请输入用户名与密码");
        }
        User user = userDao.findByUsername(username.trim());
        if (user == null || !PasswordUtil.verify(rawPassword, user.getSalt(), user.getPassword())) {
            throw new BizException("用户名或密码错误");
        }
        if (!user.isEnabled()) {
            throw new BizException("账号已停用，请联系管理员");
        }
        return user;
    }

    /** 注册读者：查重 → 生成盐 → 加密 → 落库 */
    public void register(Reader reader, String rawPassword) {
        if (reader.getUsername() == null || reader.getUsername().isBlank()) {
            throw new BizException("登录名不能为空");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new BizException("密码至少 6 位");
        }
        if (userDao.findByUsername(reader.getUsername().trim()) != null) {
            throw new BizException("登录名已存在：" + reader.getUsername());
        }
        if (userDao.existsReaderNo(reader.getReaderNo(), null)) {
            throw new BizException("读者编号已存在：" + reader.getReaderNo());
        }
        String salt = PasswordUtil.randomSalt();
        reader.setSalt(salt);
        reader.setPassword(PasswordUtil.hash(rawPassword, salt));
        reader.setRole("READER");
        if (reader.getStatus() == 0) {
            reader.setStatus(1);
        }
        if (reader.getMaxBorrow() <= 0) {
            reader.setMaxBorrow(5);
        }
        userDao.insert(reader);
    }

    public void updateProfile(User user) {
        if (user.getUserId() <= 0) {
            throw new BizException("请选择要修改的用户");
        }
        if (user instanceof Reader r && userDao.existsReaderNo(r.getReaderNo(), user.getUserId())) {
            throw new BizException("读者编号已被占用：" + r.getReaderNo());
        }
        userDao.updateProfile(user);
    }

    public List<User> search(String keyword, String role, Integer status) {
        return userDao.search(keyword, role, status);
    }

    public void changePassword(int userId, String oldPassword, String newPassword) {
        User user = userDao.findById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (!PasswordUtil.verify(oldPassword, user.getSalt(), user.getPassword())) {
            throw new BizException("原密码不正确");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new BizException("新密码至少 6 位");
        }
        String salt = PasswordUtil.randomSalt();
        userDao.updatePassword(userId, PasswordUtil.hash(newPassword, salt), salt);
    }

    public void toggleStatus(int userId, boolean enabled) {
        userDao.updateStatus(userId, enabled ? 1 : 0);
    }

    public User findById(int userId) {
        return userDao.findById(userId);
    }
}
