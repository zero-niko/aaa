package com.hznu.library.dao;

import com.hznu.library.entity.User;

import java.util.List;

/**
 * 用户数据访问。
 */
public interface UserDao extends BaseDao<User> {

    User lockForBorrow(int userId);

    User findByUsername(String username);

    /** 按姓名或卡号关键词 + 角色 + 状态筛选 */
    List<User> search(String keyword, String role, Integer status);

    int updateStatus(int userId, int status);

    /** 修改日常信息（姓名、电话、上限等），不动密码 */
    int updateProfile(User user);

    /** 单独改密码，避免盐值混在普通更新里被漏掉 */
    int updatePassword(int userId, String passwordHash, String salt, String oldSalt);

    /** 读者编号是否重复 */
    boolean existsReaderNo(String readerNo, Integer excludeId);
}
