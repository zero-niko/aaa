package com.hznu.library.entity;

/**
 * 管理员：可维护图书与读者、代读者办理借还，自身不借书。
 */
public class Admin extends User {

    private int adminLevel = 1;

    public Admin() {
        setRole("ADMIN");
        setMaxBorrow(0);
    }

    @Override
    public String getRole() {
        return "ADMIN";
    }

    @Override
    public int getBorrowDays() {
        return 0;   // 管理员不借书
    }

    public int getAdminLevel() {
        return adminLevel;
    }

    public void setAdminLevel(int adminLevel) {
        this.adminLevel = adminLevel;
    }
}
