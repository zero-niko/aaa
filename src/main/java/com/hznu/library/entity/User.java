package com.hznu.library.entity;

/**
 * 用户抽象类。承载两类角色共有的身份信息，并声明各自不同的两个行为：
 * 角色标识与可借天数。多态的分发点就在这里。
 */
public abstract class User {

    private int userId;
    private String username;
    private String password;     // SHA-256(salt + 明文)
    private String salt;
    private String realName;
    private String role;         // ADMIN / READER
    private String phone;
    private int maxBorrow = 5;
    private int status = 1;      // 1 启用，0 停用

    /** 角色标识，用于菜单装配与权限判断 */
    public abstract String getRole();

    /** 可借天数：读者按自身配置，管理员不借书 */
    public abstract int getBorrowDays();

    /**
     * 模板方法：把"能不能再借"的公共判断固定下来，
     * 子类只需提供 maxBorrow 等差异化参数。
     */
    public boolean canBorrow(int borrowing) {
        return status == 1 && borrowing < maxBorrow;
    }

    public boolean isEnabled() {
        return status == 1;
    }

    /** 对外展示的脱敏名称 */
    public String displayName() {
        String name = (realName == null || realName.isBlank()) ? username : realName;
        return name + "（" + roleLabel() + "）";
    }

    public String roleLabel() {
        return "ADMIN".equals(role) ? "管理员" : "读者";
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getSalt() {
        return salt;
    }

    public void setSalt(String salt) {
        this.salt = salt;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public int getMaxBorrow() {
        return maxBorrow;
    }

    public void setMaxBorrow(int maxBorrow) {
        this.maxBorrow = maxBorrow;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return displayName() + " #" + userId;
    }
}
