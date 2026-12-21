package com.hznu.library.web;

import com.hznu.library.entity.Book;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.Category;
import com.hznu.library.entity.Message;
import com.hznu.library.entity.Reader;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.service.BookQuery;
import com.hznu.library.service.BookService;
import com.hznu.library.service.BorrowService;
import com.hznu.library.service.MessageService;
import com.hznu.library.service.ReminderScheduler;
import com.hznu.library.service.UserService;
import com.hznu.library.util.DBUtil;
import com.hznu.library.util.BookCovers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/**
 * Web 表示层：用 JDK 自带的 HttpServer 暴露 JSON 接口并托管单页应用。
 *
 * 只做三件事：解析请求、调 Service、写 JSON。业务规则一行都不在这里，
 * 与 Swing 界面共用同一套 Service，符合设计文档里"表示层可替换"的约定。
 */
public final class WebServer {

    private final BookService bookService = new BookService();
    private final BorrowService borrowService = new BorrowService();
    private final UserService userService = new UserService();
    private final MessageService messageService = new MessageService();

    private static final DateTimeFormatter MESSAGE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** token → 会话，进程内保存，重启后需重新登录 */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    private record Session(int userId, String role, String name, String readerNo, String salt, long expireAt) {
    }

    public static void main(String[] args) {
        int port;
        try {
            port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
            if (port < 1 || port > 65535) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            System.err.println("端口必须是 1 到 65535 的整数");
            System.exit(2);
            return;
        }
        DBUtil.init();
        try {
            ReminderScheduler.ScanResult scan = ReminderScheduler.scanNow();
            if (scan.markedOverdue() > 0) {
                System.out.println("启动扫描：已将 " + scan.markedOverdue() + " 条记录置为逾期");
            }
            if (scan.newMessages() > 0) {
                System.out.println("启动扫描：已生成 " + scan.newMessages() + " 条提醒消息");
            }
        } catch (RuntimeException e) {
            System.err.println("逾期扫描失败：" + e.getMessage());
        }
        ReminderScheduler.start();
        new WebServer().start(port);
    }

    private static String localUrl;

    /** EXE 内嵌网页只在回环地址监听，端口由系统分配，不干扰独立网页服务。 */
    public static synchronized String desktopUrl() throws IOException {
        if (localUrl == null) {
            int port = new WebServer().listen(new InetSocketAddress("127.0.0.1", 0));
            localUrl = "http://127.0.0.1:" + port;
        }
        return localUrl;
    }

    private int listen(InetSocketAddress address) throws IOException {
        HttpServer server = HttpServer.create(address, 0);
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        return server.getAddress().getPort();
    }

    void start(int port) {
        try {
            listen(new InetSocketAddress(port));
            String address = "http://localhost:" + port;
            System.out.println("图书管理系统 Web 版已启动：" + address);
            if (Boolean.getBoolean("library.openBrowser")) {
                try {
                    java.awt.Desktop.getDesktop().browse(java.net.URI.create(address));
                } catch (IOException | RuntimeException e) {
                    System.out.println("请手动打开 " + address);
                }
            }
            System.out.println("按 Ctrl+C 停止");
        } catch (IOException e) {
            System.err.println("端口 " + port + " 启动失败：" + e.getMessage());
            System.err.println("可能已被占用，换一个端口： java ... WebServer 8081");
            System.exit(1);
        }
    }

    /* ============================== 路由 ============================== */

    private void handleApi(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            switch (path) {
                case "/api/login" -> login(ex);
                case "/api/password" -> changePassword(ex);
                case "/api/logout" -> logout(ex);
                case "/api/me" -> me(ex);
                case "/api/revision" -> {
                    if (requireLogin(ex) != null) {
                        send(ex, 200, Json.obj("ok", true, "revision", DBUtil.revision(),
                                "today", Json.date(LocalDate.now())));
                    }
                }
                case "/api/dashboard" -> dashboard(ex);
                case "/api/books" -> books(ex);
                case "/api/categories" -> categories(ex);
                case "/api/books/save" -> saveBook(ex);
                case "/api/books/delete" -> deleteBook(ex);
                case "/api/borrows" -> borrows(ex);
                case "/api/borrows/reader" -> lookupReader(ex);
                case "/api/borrows/borrow" -> doBorrow(ex);
                case "/api/borrows/self" -> doSelfBorrow(ex);
                case "/api/borrows/return" -> doReturn(ex);
                case "/api/borrows/renew" -> doRenew(ex);
                case "/api/messages" -> messages(ex);
                case "/api/messages/unread" -> unreadMessages(ex);
                case "/api/messages/read" -> readMessage(ex);
                case "/api/messages/read-all" -> readAllMessages(ex);
                case "/api/readers" -> readers(ex);
                case "/api/readers/save" -> saveReader(ex);
                case "/api/readers/toggle" -> toggleReader(ex);
                case "/api/stats" -> stats(ex);
                default -> send(ex, 404, Json.obj("ok", false, "message", Json.str("接口不存在：" + path)));
            }
        } catch (BizException e) {
            send(ex, 400, Json.obj("ok", false, "message", Json.str(e.getMessage())));
        } catch (Exception e) {
            e.printStackTrace();
            send(ex, 500, Json.obj("ok", false, "message", Json.str("服务器错误：" + e.getMessage())));
        } finally {
            ex.close();
        }
    }

    /* ============================== 登录与会话 ============================== */

    private void login(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            send(ex, 405, err("请用 POST"));
            return;
        }
        Map<String, Object> body = Json.parse(readBody(ex));
        User user = userService.login(Json.getStr(body, "username", ""), Json.getStr(body, "password", ""));
        String token = UUID.randomUUID().toString().replace("-", "");
        String readerNo = user instanceof Reader r ? r.getReaderNo() : null;
        sessions.put(token, new Session(user.getUserId(), user.getRole(), user.getRealName(),
                readerNo, user.getSalt(), System.currentTimeMillis() + 30 * 60 * 1000L));
        ex.getResponseHeaders().add("Set-Cookie",
                "LIB_TOKEN=" + token + "; Path=/; HttpOnly; Max-Age=1800; SameSite=Lax");
        send(ex, 200, Json.obj("ok", true, "token", Json.str(token), "user", userJson(user)));
    }

    private void changePassword(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            send(ex, 405, err("请用 POST"));
            return;
        }
        Session current = requireLogin(ex);
        if (current == null) return;
        var body = Json.parse(readBody(ex));
        userService.changePassword(current.userId(), Json.getStr(body, "oldPassword", ""),
                Json.getStr(body, "newPassword", ""), Json.getStr(body, "confirmPassword", ""));
        sessions.values().removeIf(session -> session.userId() == current.userId());
        logout(ex);
    }

    private void logout(HttpExchange ex) throws IOException {
        String token = token(ex);
        if (token != null) {
            sessions.remove(token);
        }
        ex.getResponseHeaders().add("Set-Cookie", "LIB_TOKEN=; Path=/; Max-Age=0");
        send(ex, 200, Json.obj("ok", true));
    }

    private void me(HttpExchange ex) throws IOException {
        Session s = session(ex);
        if (s == null) {
            send(ex, 401, err("未登录"));
            return;
        }
        send(ex, 200, Json.obj("ok", true, "user", Json.obj(
                "userId", s.userId(),
                "name", Json.str(s.name()),
                "role", Json.str(s.role()),
                "roleLabel", Json.str("ADMIN".equals(s.role()) ? "管理员" : "读者"),
                "readerNo", Json.str(s.readerNo()))));
    }

    private Session session(HttpExchange ex) {
        String token = token(ex);
        if (token == null) {
            return null;
        }
        Session s = sessions.get(token);
        if (s == null) {
            return null;
        }
        User current = userService.findById(s.userId());
        if (s.expireAt() < System.currentTimeMillis() || current == null || !current.isEnabled()
                || !s.salt().equals(current.getSalt())) {
            sessions.remove(token);
            return null;
        }
        return s;
    }

    private Session requireLogin(HttpExchange ex) throws IOException {
        Session s = session(ex);
        if (s == null) {
            send(ex, 401, err("登录已过期，请重新登录"));
        }
        return s;
    }

    private Session requireAdmin(HttpExchange ex) throws IOException {
        Session s = requireLogin(ex);
        if (s != null && !"ADMIN".equals(s.role())) {
            send(ex, 403, err("需要管理员权限"));
            return null;
        }
        return s;
    }

    private static String token(HttpExchange ex) {
        return cookie(ex, "LIB_TOKEN");
    }

    private static String cookie(HttpExchange ex, String name) {
        List<String> headers = ex.getRequestHeaders().get("Cookie");
        if (headers == null) {
            return null;
        }
        for (String h : headers) {
            for (String part : h.split(";")) {
                String p = part.trim();
                if (p.startsWith(name + "=")) {
                    return p.substring(name.length() + 1);
                }
            }
        }
        return null;
    }

    /* ============================== 工作台与统计 ============================== */

    private void dashboard(HttpExchange ex) throws IOException {
        if (requireLogin(ex) == null) {
            return;
        }
        List<BorrowRecord> active = borrowService.listActive();
        List<BorrowRecord> overdue = borrowService.listOverdue();
        List<String> recent = new ArrayList<>();
        for (int i = 0; i < Math.min(10, active.size()); i++) {
            recent.add(recordJson(active.get(i)));
        }
        List<String> overdueJson = new ArrayList<>();
        for (int i = 0; i < Math.min(5, overdue.size()); i++) {
            overdueJson.add(recordJson(overdue.get(i)));
        }
        int[] week = borrowService.last7Days();
        StringBuilder w = new StringBuilder("[");
        for (int i = 0; i < week.length; i++) {
            w.append(i > 0 ? "," : "").append(week[i]);
        }
        w.append(']');
        send(ex, 200, Json.obj(
                "ok", true,
                "totalCopies", bookService.totalCopies(),
                "activeCount", active.size(),
                "todayCount", borrowService.countToday(),
                "overdueCount", overdue.size(),
                "recent", "[" + String.join(",", recent) + "]",
                "overdue", "[" + String.join(",", overdueJson) + "]",
                "week", w.toString()));
    }

    private void stats(HttpExchange ex) throws IOException {
        if (requireAdmin(ex) == null) {
            return;
        }
        List<String> rank = new ArrayList<>();
        for (Map<String, Object> m : borrowService.rank(6)) {
            rank.add(Json.obj("bookId", m.get("book_id"), "title", Json.str(String.valueOf(m.get("title"))),
                    "count", Json.num(m.get("cnt"))));
        }
        List<String> cats = new ArrayList<>();
        for (Map<String, Object> m : bookService.categoryStatistics()) {
            cats.add(Json.obj("name", Json.str(String.valueOf(m.get("name"))),
                    "count", Json.num(m.get("cnt"))));
        }
        List<String> overdue = new ArrayList<>();
        for (BorrowRecord r : borrowService.listOverdue()) {
            overdue.add(recordJson(r));
        }
        send(ex, 200, Json.obj("ok", true,
                "rank", "[" + String.join(",", rank) + "]",
                "categories", "[" + String.join(",", cats) + "]",
                "overdue", "[" + String.join(",", overdue) + "]"));
    }

    /* ============================== 图书 ============================== */

    private void books(HttpExchange ex) throws IOException {
        if (requireLogin(ex) == null) {
            return;
        }
        Map<String, String> qs = query(ex);
        if (qs.containsKey("id")) {
            Book item = bookService.findById(parseInt(qs.get("id"), 0));
            if (item == null) throw new BizException("图书不存在");
            send(ex, 200, Json.obj("ok", true, "item", bookJson(item)));
            return;
        }
        BookQuery q = new BookQuery(qs.getOrDefault("keyword", ""));
        String cid = qs.get("categoryId");
        if (cid != null && !cid.isBlank() && !"0".equals(cid)) {
            q.setCategoryId(Integer.parseInt(cid));
        }
        q.setFuzzy(!"0".equals(qs.get("fuzzy")) && !"false".equalsIgnoreCase(qs.get("fuzzy")));
        q.setOnlyAvailable("1".equals(qs.get("onlyAvailable")));
        q.setOnlyBorrowedOut("1".equals(qs.get("onlyBorrowedOut")));
        q.setPage(parseInt(qs.get("page"), 1));
        q.setPageSize(Math.min(40, parseInt(qs.get("size"), 8)));
        String sort = qs.get("sort");
        if (sort != null && !sort.isBlank()) {
            q.setSortField(sort);
            q.setAscending("asc".equalsIgnoreCase(qs.getOrDefault("order", "asc")));
        }
        List<Book> list = bookService.search(q);
        List<String> items = new ArrayList<>();
        for (Book b : list) {
            items.add(bookJson(b));
        }
        send(ex, 200, Json.obj("ok", true,
                "total", bookService.count(q),
                "page", q.getPage(),
                "size", q.getPageSize(),
                "items", "[" + String.join(",", items) + "]"));
    }

    private void categories(HttpExchange ex) throws IOException {
        if (requireLogin(ex) == null) {
            return;
        }
        List<String> items = new ArrayList<>();
        for (Category c : bookService.categories()) {
            items.add(Json.obj("id", c.getCategoryId(), "name", Json.str(c.getName())));
        }
        send(ex, 200, Json.obj("ok", true, "items", "[" + String.join(",", items) + "]"));
    }

    private void saveBook(HttpExchange ex) throws IOException {
        if (requireAdmin(ex) == null) {
            return;
        }
        Map<String, Object> m = Json.parse(readBody(ex));
        int id = Json.getInt(m, "bookId", 0);
        Book b = id > 0 ? bookService.findById(id) : new Book();
        if (b == null) throw new BizException("图书不存在");
        b.setSynopsis(Json.getStr(m, "synopsis", b.getSynopsis()));
        b.setCallNumber(Json.getStr(m, "callNumber", b.getCallNumber()));
        b.setShelf(Json.getStr(m, "shelf", b.getShelf()));
        b.setLanguage(Json.getStr(m, "language", b.getLanguage()));
        if (m.containsKey("pages")) {
            String pages = Json.getStr(m, "pages", "").trim();
            try {
                b.setPages(pages.isEmpty() ? null : Integer.valueOf(pages));
            } catch (NumberFormatException invalid) {
                throw new BizException("页数应为正整数");
            }
        }
        if (m.containsKey("cover")) {
            String upload = Json.getStr(m, "cover", "");
            try {
                b.setCover(upload.isEmpty() ? null
                        : BookCovers.normalize(java.util.Base64.getDecoder().decode(upload)));
            } catch (IllegalArgumentException invalid) {
                throw new BizException("封面数据无效");
            }
        }
        b.setIsbn(Json.getStr(m, "isbn", "").trim());
        b.setTitle(Json.getStr(m, "title", "").trim());
        b.setAuthor(Json.getStr(m, "author", "").trim());
        b.setPublisher(Json.getStr(m, "publisher", "").trim());
        int cid = Json.getInt(m, "categoryId", 0);
        b.setCategoryId(cid > 0 ? cid : null);
        String price = Json.getStr(m, "price", "0");
        b.setPrice(new BigDecimal(price.isEmpty() ? "0" : price));
        b.setTotalCount(Json.getInt(m, "totalCount", 1));
        String date = Json.getStr(m, "publishDate", "");
        b.setPublishDate(date.isBlank() ? null : date);
        if (b.getBookId() > 0) {
            bookService.updateBook(b);
        } else {
            bookService.addBook(b);
        }
        send(ex, 200, Json.obj("ok", true));
    }

    private void deleteBook(HttpExchange ex) throws IOException {
        if (requireAdmin(ex) == null) {
            return;
        }
        Map<String, Object> m = Json.parse(readBody(ex));
        bookService.deleteBook(Json.getInt(m, "bookId", 0));
        send(ex, 200, Json.obj("ok", true));
    }

    /* ============================== 借阅 ============================== */

    private void borrows(HttpExchange ex) throws IOException {
        Session s = requireLogin(ex);
        if (s == null) {
            return;
        }
        String scope = query(ex).getOrDefault("scope", "active");
        List<BorrowRecord> list;
        if (!"ADMIN".equals(s.role()) || "mine".equals(scope)) {
            list = borrowService.listByUser(s.userId(), false);
        } else if ("overdue".equals(scope)) {
            list = borrowService.listOverdue();
        } else {
            list = borrowService.listActive();
        }
        List<String> items = new ArrayList<>();
        for (BorrowRecord r : list) {
            items.add(recordJson(r));
        }
        send(ex, 200, Json.obj("ok", true, "items", "[" + String.join(",", items) + "]"));
    }

    private void lookupReader(HttpExchange ex) throws IOException {
        if (requireAdmin(ex) == null) {
            return;
        }
        String q = query(ex).getOrDefault("q", "");
        User u = borrowService.findReader(q);
        if (u == null) {
            send(ex, 404, err("未找到读者：" + q));
            return;
        }
        send(ex, 200, Json.obj("ok", true,
                "user", Json.obj("userId", u.getUserId(), "name", Json.str(u.getRealName()),
                        "readerNo", Json.str(u instanceof Reader r ? r.getReaderNo() : ""),
                        "quota", borrowService.remainingQuota(u))));
    }

    private void doBorrow(HttpExchange ex) throws IOException {
        if (requireAdmin(ex) == null) {
            return;
        }
        Map<String, Object> m = Json.parse(readBody(ex));
        String reader = Json.getStr(m, "reader", "");
        String code = Json.getStr(m, "book", "");
        User u = borrowService.findReader(reader);
        if (u == null) {
            send(ex, 400, err("未找到读者：" + reader));
            return;
        }
        Book book = findBook(code);
        if (book == null) {
            send(ex, 400, err("未找到图书：" + code));
            return;
        }
        BorrowRecord r = borrowService.borrow(u.getUserId(), book.getBookId());
        send(ex, 200, Json.obj("ok", true, "record", recordJson(r)));
    }

    /** 读者自助借书：借阅人只取当前登录会话，不接收前端传入的读者号。 */
    private void doSelfBorrow(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            send(ex, 405, err("请用 POST"));
            return;
        }
        Session current = requireLogin(ex);
        if (current == null) {
            return;
        }
        if (!"READER".equals(current.role())) {
            send(ex, 403, err("只有读者可以自助借书"));
            return;
        }
        int bookId = Json.getInt(Json.parse(readBody(ex)), "bookId", 0);
        if (bookId <= 0) {
            throw new BizException("缺少图书编号");
        }
        BorrowRecord record = borrowService.borrow(current.userId(), bookId);
        send(ex, 200, Json.obj("ok", true, "record", recordJson(record)));
    }

    private long permittedLoan(HttpExchange ex, Session current) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) throw new BizException("请用 POST");
        long id = Json.getInt(Json.parse(readBody(ex)), "recordId", 0);
        if (!"ADMIN".equals(current.role()) && borrowService.listByUser(current.userId(), true)
                .stream().noneMatch(record -> record.getRecordId() == id)) {
            throw new BizException("只能操作本人在借的记录");
        }
        return id;
    }

    private void doReturn(HttpExchange ex) throws IOException {
        Session current = requireLogin(ex);
        if (current == null) return;
        BigDecimal fine = borrowService.returnBook(permittedLoan(ex, current), current.userId());
        send(ex, 200, Json.obj("ok", true, "fine", Json.num(fine)));
    }

    private void doRenew(HttpExchange ex) throws IOException {
        Session current = requireLogin(ex);
        if (current == null) return;
        LocalDate due = borrowService.renew(permittedLoan(ex, current));
        send(ex, 200, Json.obj("ok", true, "dueDate", Json.date(due)));
    }

    private Book findBook(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        try {
            return bookService.findById(Integer.parseInt(code.trim()));
        } catch (NumberFormatException ignored) {
            // 不是编号，按 ISBN 查
        }
        return bookService.resolveForLoan(code);
    }

    /* ============================== 消息 ============================== */

    private void messages(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) {
            send(ex, 405, err("请用 GET"));
            return;
        }
        Session current = requireLogin(ex);
        if (current == null) {
            return;
        }
        boolean onlyUnread = "1".equals(query(ex).getOrDefault("unread", "0"));
        List<Message> list = messageService.listByUser(current.userId(), onlyUnread);
        List<String> items = new ArrayList<>();
        for (Message m : list) {
            items.add(messageJson(m));
        }
        send(ex, 200, Json.obj("ok", true,
                "unread", messageService.countUnread(current.userId()),
                "items", "[" + String.join(",", items) + "]"));
    }

    private void unreadMessages(HttpExchange ex) throws IOException {
        Session current = requireLogin(ex);
        if (current == null) {
            return;
        }
        send(ex, 200, Json.obj("ok", true,
                "unread", messageService.countUnread(current.userId())));
    }

    private void readMessage(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            send(ex, 405, err("请用 POST"));
            return;
        }
        Session current = requireLogin(ex);
        if (current == null) {
            return;
        }
        int messageId = Json.getInt(Json.parse(readBody(ex)), "messageId", 0);
        messageService.markRead(messageId, current.userId());
        send(ex, 200, Json.obj("ok", true,
                "unread", messageService.countUnread(current.userId())));
    }

    private void readAllMessages(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            send(ex, 405, err("请用 POST"));
            return;
        }
        Session current = requireLogin(ex);
        if (current == null) {
            return;
        }
        int changed = messageService.markAllRead(current.userId());
        send(ex, 200, Json.obj("ok", true, "changed", changed, "unread", 0));
    }

    /* ============================== 读者 ============================== */

    private void readers(HttpExchange ex) throws IOException {
        if (requireAdmin(ex) == null) {
            return;
        }
        Map<String, String> qs = query(ex);
        String status = qs.get("status");
        Integer st = status == null || status.isBlank() ? null : Integer.parseInt(status);
        String role = qs.get("role");
        List<User> users = userService.search(qs.getOrDefault("keyword", ""),
                role == null || role.isBlank() ? null : role, st);
        List<String> items = new ArrayList<>();
        for (User u : users) {
            items.add(Json.obj(
                    "userId", u.getUserId(),
                    "username", Json.str(u.getUsername()),
                    "name", Json.str(u.getRealName()),
                    "role", Json.str(u.getRole()),
                    "roleLabel", Json.str(u.roleLabel()),
                    "readerNo", Json.str(u instanceof Reader r ? r.getReaderNo() : ""),
                    "phone", Json.str(u.getPhone()),
                    "borrowDays", u.getBorrowDays(),
                    "maxBorrow", u.getMaxBorrow(),
                    "status", u.getStatus()));
        }
        send(ex, 200, Json.obj("ok", true, "items", "[" + String.join(",", items) + "]"));
    }

    private void saveReader(HttpExchange ex) throws IOException {
        if (requireAdmin(ex) == null) {
            return;
        }
        Map<String, Object> m = Json.parse(readBody(ex));
        int userId = Json.getInt(m, "userId", 0);
        if (userId > 0) {
            User u = userService.findById(userId);
            if (u == null) {
                send(ex, 400, err("读者不存在"));
                return;
            }
            u.setRealName(Json.getStr(m, "name", u.getRealName()));
            u.setPhone(Json.getStr(m, "phone", u.getPhone()));
            u.setMaxBorrow(Json.getInt(m, "maxBorrow", u.getMaxBorrow()));
            if (u instanceof Reader reader) {
                reader.setBorrowDays(Json.getInt(m, "borrowDays", reader.getBorrowDays()));
                if (reader.getBorrowDays() < 1) throw new BizException("可借天数必须为正数");
            }
            userService.updateProfile(u);
        } else {
            Reader r = new Reader();
            r.setUsername(Json.getStr(m, "username", "").trim());
            r.setRealName(Json.getStr(m, "name", "").trim());
            r.setReaderNo(Json.getStr(m, "readerNo", "").trim());
            r.setPhone(Json.getStr(m, "phone", ""));
            r.setMaxBorrow(Json.getInt(m, "maxBorrow", 5));
            r.setBorrowDays(Json.getInt(m, "borrowDays", 30));
            if (r.getBorrowDays() < 1) throw new BizException("可借天数必须为正数");
            r.setStatus(1);
            userService.register(r, Json.getStr(m, "password", ""), Json.getStr(m, "confirmPassword", ""));
        }
        send(ex, 200, Json.obj("ok", true));
    }

    private void toggleReader(HttpExchange ex) throws IOException {
        Session current = requireAdmin(ex);
        if (current == null) return;
        Map<String, Object> m = Json.parse(readBody(ex));
        int target = Json.getInt(m, "userId", 0);
        if (target == current.userId()) throw new BizException("不能停用当前登录的账号");
        userService.toggleStatus(target, Json.getBool(m, "enabled"));
        send(ex, 200, Json.obj("ok", true));
    }

    /* ============================== 序列化 ============================== */

    private static String userJson(User u) {
        String readerNo = u instanceof Reader r ? r.getReaderNo() : null;
        return Json.obj(
                "userId", u.getUserId(),
                "username", Json.str(u.getUsername()),
                "name", Json.str(u.getRealName()),
                "role", Json.str(u.getRole()),
                "roleLabel", Json.str(u.roleLabel()),
                "readerNo", Json.str(readerNo),
                "maxBorrow", u.getMaxBorrow(),
                "borrowDays", u.getBorrowDays());
    }

    private static String bookJson(Book b) {
        return Json.obj(
                "bookId", b.getBookId(),
                "isbn", Json.str(b.getIsbn()),
                "title", Json.str(b.getTitle()),
                "author", Json.str(b.getAuthor()),
                "publisher", Json.str(b.getPublisher()),
                "categoryId", b.getCategoryId() == null ? "null" : b.getCategoryId().toString(),
                "categoryName", Json.str(b.getCategoryName()),
                "price", Json.num(b.getPrice()),
                "totalCount", b.getTotalCount(),
                "availableCount", b.getAvailableCount(),
                "publishDate", Json.str(b.getPublishDate()),
                "synopsis", Json.str(b.getSynopsis()),
                "callNumber", Json.str(b.getCallNumber()),
                "shelf", Json.str(b.getShelf()),
                "language", Json.str(b.getLanguage()),
                "pages", Json.num(b.getPages()),
                "coverUrl", Json.str(BookCovers.dataUrl(b)),
                "customCover", b.getCover() != null,
                "available", b.isAvailable());
    }

    private static String recordJson(BorrowRecord r) {
        return Json.obj(
                "recordId", r.getRecordId(),
                "userId", r.getUserId(),
                "readerName", Json.str(r.getReaderName()),
                "readerNo", Json.str(r.getReaderNo()),
                "bookId", r.getBookId(),
                "bookTitle", Json.str(r.getBookTitle()),
                "borrowDate", Json.date(r.getBorrowDate()),
                "dueDate", Json.date(r.getDueDate()),
                "returnDate", Json.date(r.getReturnDate()),
                "status", r.getStatus(),
                "statusLabel", Json.str(r.getBorrowStatus() == null ? "" : r.getBorrowStatus().getLabel()),
                "overdueDays", r.isOverdue() ? r.overdueDays() : 0,
                "fine", Json.num(r.displayFine()));
    }

    private static String messageJson(Message m) {
        return Json.obj(
                "messageId", m.getMessageId(),
                "userId", m.getUserId(),
                "type", Json.str(m.getType()),
                "typeLabel", Json.str(m.getTypeLabel()),
                "title", Json.str(m.getTitle()),
                "content", Json.str(m.getContent()),
                "read", m.isRead(),
                "createTime", m.getCreateTime() == null ? "null"
                        : Json.str(m.getCreateTime().format(MESSAGE_TIME)),
                "relatedRecordId", m.getRelatedRecordId() == null ? "null" : m.getRelatedRecordId());
    }

    /* ============================== 静态资源 ============================== */

    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.contains("..")) {
            send(ex, 403, err("非法路径"));
            return;
        }
        if ("/".equals(path)) {
            path = "/index.html";
        }
        String resource = "/web" + path;
        try (InputStream in = WebServer.class.getResourceAsStream(resource)) {
            if (in == null) {
                byte[] notFound = "404 Not Found".getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
                ex.sendResponseHeaders(404, notFound.length);
                try (OutputStream out = ex.getResponseBody()) {
                    out.write(notFound);
                }
                return;
            }
            byte[] data = in.readAllBytes();
            ex.getResponseHeaders().add("Content-Type", contentType(path) + "; charset=utf-8");
            ex.sendResponseHeaders(200, data.length);
            try (OutputStream out = ex.getResponseBody()) {
                out.write(data);
            }
        }
    }

    private static String contentType(String path) {
        if (path.endsWith(".css")) {
            return "text/css";
        }
        if (path.endsWith(".js")) {
            return "application/javascript";
        }
        if (path.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (path.endsWith(".png")) {
            return "image/png";
        }
        return "text/html";
    }

    /* ============================== 请求工具 ============================== */

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            int limit = 7 * 1024 * 1024;
            byte[] data = in.readNBytes(limit + 1);
            if (data.length > limit) throw new BizException("提交内容过大，封面上限为 5 MB");
            return new String(data, StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> map = new ConcurrentHashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split("&")) {
            int i = pair.indexOf('=');
            if (i < 0) {
                continue;
            }
            String k = URLDecoder.decode(pair.substring(0, i), StandardCharsets.UTF_8);
            String v = URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8);
            map.put(k, v);
        }
        return map;
    }

    private static int parseInt(String s, int def) {
        try {
            return s == null ? def : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String err(String message) {
        return Json.obj("ok", false, "message", Json.str(message));
    }

    private static void send(HttpExchange ex, int status, String body) throws IOException {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().add("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, data.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(data);
        }
    }
}
