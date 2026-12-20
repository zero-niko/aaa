package com.hznu.library.service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 逾期扫描和消息生成的定时任务。
 * 扫描本身是幂等的：借阅状态用条件更新，消息用 bizKey 唯一约束防重。
 * 多个客户端（桌面版、网页版）同时开启时，重复执行也不会产生重复提醒。
 */
public final class ReminderScheduler {

    private static final long PERIOD_SECONDS = 60;
    private static ScheduledExecutorService executor;

    private ReminderScheduler() {
    }

    public record ScanResult(int markedOverdue, int newMessages) {
    }

    /** 立即扫描一次：先把到期未还置为逾期，再补发尚未生成的消息。 */
    public static ScanResult scanNow() {
        int marked = new BorrowService().markOverdue();
        int messages = new MessageService().generateOverdueMessages();
        return new ScanResult(marked, messages);
    }

    /** 启动常驻定时任务；同一进程只启动一次，线程为守护线程，不阻塞退出。 */
    public static synchronized void start() {
        if (executor != null) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "library-reminder");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(ReminderScheduler::scanQuietly,
                PERIOD_SECONDS, PERIOD_SECONDS, TimeUnit.SECONDS);
    }

    private static void scanQuietly() {
        try {
            scanNow();
        } catch (RuntimeException e) {
            System.err.println("自动提醒扫描失败，稍后重试：" + e.getMessage());
        }
    }
}
