package com.hznu.library.util;

import com.hznu.library.exception.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * 连接管理。
 *
 * 事务写法：Service 调 {@link #begin()} 把连接绑定到当前线程，DAO 通过
 * {@link #getConnection()} 拿到同一个连接，Service 结束时 commit/rollback 并 {@link #end()}。
 * DAO 里的 {@link #close(Connection)} 只在"非事务连接"时才真正关闭，避免把事务连接关掉。
 */
public final class DBUtil {

    private static final ThreadLocal<Connection> TX_CONNECTION = new ThreadLocal<>();
    private static String driver;
    private static String url;
    private static String username;
    private static String password;
    private static boolean initialized;

    private DBUtil() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = DBUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) {
                throw new DataAccessException("找不到 db.properties");
            }
            p.load(in);
        } catch (IOException e) {
            throw new DataAccessException("读取 db.properties 失败", e);
        }
        driver = p.getProperty("jdbc.driver", "org.h2.Driver");
        url = resolveUrl(p.getProperty("jdbc.url"));
        username = p.getProperty("jdbc.username", "sa");
        password = p.getProperty("jdbc.password", "");
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException e) {
            throw new DataAccessException("数据库驱动不存在：" + driver, e);
        }
        if (url != null && url.startsWith("jdbc:h2")) {
            initEmbeddedSchema();
        }
        initialized = true;
    }

    /** 所有入口共用用户级数据目录，不依赖启动位置、可执行文件路径或相邻文件夹。 */
    static Path dataDirectory(String override, String localAppData, String userHome) {
        if (override != null && !override.isBlank()) {
            Path explicit = Path.of(override);
            if (!explicit.isAbsolute()) throw new DataAccessException("LIBRARY_DATA_DIR 需要设置为绝对路径");
            return explicit.normalize();
        }
        if (localAppData != null && !localAppData.isBlank() && Path.of(localAppData).isAbsolute()) {
            return Path.of(localAppData, "LibrarySystem", "data").normalize();
        }
        return Path.of(userHome, ".library-system", "data").toAbsolutePath().normalize();
    }

    private static String resolveUrl(String configured) {
        String prefix = "jdbc:h2:${library.data}/library;";
        if (configured == null || !configured.startsWith(prefix)) return configured;
        Path data = dataDirectory(System.getenv("LIBRARY_DATA_DIR"),
                System.getenv("LOCALAPPDATA"), System.getProperty("user.home"));
        String path = data.resolve("library").toString().replace('\\', '/');
        if (path.contains(";")) throw new DataAccessException("数据库目录不能包含分号");
        System.out.println("图书数据库：" + path + ".mv.db");
        return "jdbc:h2:" + path + ";" + configured.substring(prefix.length());
    }

    /** H2 在同一进程和自动混合模式下均可查询表的最后变更序号。 */
    public static long revision() {
        init();
        if (!url.startsWith("jdbc:h2:")) return 0;
        Connection conn = getConnection();
        try (Statement stmt = conn.createStatement();
             var rows = stmt.executeQuery("SELECT MAX(last_modification) FROM information_schema.tables "
                     + "WHERE table_schema = CURRENT_SCHEMA AND table_name IN "
                     + "('t_book','t_borrow_record','t_user','t_category','t_message')")) {
            return rows.next() ? rows.getLong(1) : 0;
        } catch (SQLException ex) {
            throw new DataAccessException("无法读取数据版本", ex);
        } finally {
            close(conn);
        }
    }

    /** 测试进程专用，拒绝复用任何已打开的业务库。 */
    public static synchronized void initTestDatabase() {
        if (initialized) {
            throw new IllegalStateException("请在独立进程中运行测试");
        }
        url = "jdbc:h2:mem:smoke;MODE=MySQL;DATABASE_TO_LOWER=TRUE;"
                + "CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";
        username = "sa";
        password = "";
        initEmbeddedSchema();
        initialized = true;
    }

    /** 嵌入式数据库首次启动时建表并灌初始数据；MySQL 由用户执行 sql/ 下的脚本 */
    private static void initEmbeddedSchema() {
        try (Connection conn = DriverManager.getConnection(url, username, password)) {
            boolean existing = tableExists(conn);
            if (existing) {
                if (!columnExists(conn, "t_book", "cover")) {
                    executeScripts(conn, "upgrade-catalog-h2.sql");
                }
                // 消息表也支持旧库原地升级；CREATE TABLE IF NOT EXISTS 保证重复启动安全
                executeScripts(conn, "upgrade-message-h2.sql");
                return;
            }
            executeScripts(conn, "schema-h2.sql", "init-h2.sql");
        } catch (SQLException e) {
            throw new DataAccessException("初始化嵌入式数据库失败", e);
        }
    }

    private static void executeScripts(Connection conn, String... names) throws SQLException {
        try (Statement st = conn.createStatement()) {
            for (String name : names) {
                for (String sql : readScript(name)) {
                    st.execute(sql);
                }
            }
        }
    }

    private static boolean columnExists(Connection conn, String table, String column) throws SQLException {
        try (var rs = conn.getMetaData().getColumns(null, conn.getSchema(), table, column)) {
            return rs.next();
        }
    }

    private static boolean tableExists(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.executeQuery("SELECT 1 FROM t_book WHERE 1 = 0");
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    private static List<String> readScript(String name) {
        List<String> result = new ArrayList<>();
        try (InputStream in = DBUtil.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) {
                throw new DataAccessException("找不到脚本：" + name);
            }
            String text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String block : text.split(";")) {
                StringBuilder sb = new StringBuilder();
                for (String line : block.split("\n")) {
                    String l = line.trim();
                    // 逐行剔除注释与空行：不能按"块是否以 -- 开头"整块跳过，
                    // 否则首块里的建表语句会连同注释一起被丢掉
                    if (l.isEmpty() || l.startsWith("--")) {
                        continue;
                    }
                    sb.append(line).append('\n');
                }
                String cleaned = sb.toString().trim();
                if (!cleaned.isEmpty()) {
                    result.add(cleaned);
                }
            }
            return result;
        } catch (IOException e) {
            throw new DataAccessException("读取脚本失败：" + name, e);
        }
    }

    /** 取连接：事务中返回线程绑定连接，否则新建 */
    public static Connection getConnection() {
        init();
        Connection bound = TX_CONNECTION.get();
        if (bound != null) {
            return bound;
        }
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            throw new DataAccessException("获取数据库连接失败", e);
        }
    }

    /** 开启事务 */
    public static void begin() {
        if (TX_CONNECTION.get() != null) {
            throw new IllegalStateException("当前线程已有未结束的事务");
        }
        Connection conn = getConnection();
        try {
            conn.setAutoCommit(false);
        } catch (SQLException e) {
            close(conn);
            throw new DataAccessException("开启事务失败", e);
        }
        TX_CONNECTION.set(conn);
    }

    public static void commit() {
        Connection conn = TX_CONNECTION.get();
        if (conn == null) {
            return;
        }
        try {
            conn.commit();
        } catch (SQLException e) {
            throw new DataAccessException("提交事务失败", e);
        }
    }

    public static void rollback() {
        Connection conn = TX_CONNECTION.get();
        if (conn == null) {
            return;
        }
        try {
            conn.rollback();
        } catch (SQLException e) {
            // 回滚失败只能记日志，不再向上抛，避免掩盖原始异常
            System.err.println("回滚失败：" + e.getMessage());
        }
    }

    /** 结束事务：恢复自动提交并归还连接 */
    public static void end() {
        Connection conn = TX_CONNECTION.get();
        if (conn == null) {
            return;
        }
        TX_CONNECTION.remove();
        try {
            conn.setAutoCommit(true);
        } catch (SQLException ignored) {
            // 连接即将关闭，忽略
        }
        try {
            conn.close();
        } catch (SQLException ignored) {
            // 忽略
        }
    }

    /** 关闭连接：事务连接留给 Service 收尾，不在这里关 */
    public static void close(Connection conn) {
        if (conn == null || conn == TX_CONNECTION.get()) {
            return;
        }
        try {
            conn.close();
        } catch (SQLException ignored) {
            // 忽略
        }
    }
}
