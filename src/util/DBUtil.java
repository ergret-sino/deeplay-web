package util;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * 数据库连接工具。
 * 连接参数按“环境变量 > classpath 下的 db.properties > 类里的默认值”三级取，
 * 换机器、换实例、换账号都只改配置，不用动代码。
 * 第一次取连接时会顺带检查数据库和数据表，缺了就地补上，
 * 所以新环境只要 SQL Server 在跑、账号能登录，就不必先手动跑建库脚本。
 */
public final class DBUtil {

    private static final String DRIVER = "com.microsoft.sqlserver.jdbc.SQLServerDriver";

    // 以下的默认值是给本机默认实例准备的，实际使用时优先读 db.properties 和环境变量
    private static String host = "localhost";
    private static String port = "1433";
    private static String database = "PlantDB";
    private static String user = "sa";
    private static String password = "123456";
    private static String params = "encrypt=false;";

    private static volatile boolean ready = false;

    private DBUtil() {}

    /** 取一个连接。参数和表结构在第一次调用时准备好，之后直接用。 */
    public static Connection getConnection() throws SQLException {
        ensureReady();
        return DriverManager.getConnection(url(database), user, password);
    }

    // 首次调用的准备工作：读配置、注册驱动、补库、补表。用 synchronized 防止并发重复执行
    private static synchronized void ensureReady() throws SQLException {
        if (ready) return;
        loadConfig();
        try {
            Class.forName(DRIVER);
        } catch (ClassNotFoundException e) {
            throw new SQLException("找不到 SQL Server 驱动，请确认 WEB-INF/lib 下的 mssql-jdbc 还在", e);
        }
        createDatabaseIfAbsent();
        createTablesIfAbsent();
        ready = true;
    }

    // 三个来源依次覆盖：环境变量最优先，其次是 db.properties，最后保留默认值
    private static void loadConfig() {
        Properties p = new Properties();
        InputStream in = DBUtil.class.getClassLoader().getResourceAsStream("db.properties");
        if (in != null) {
            try {
                p.load(in);
            } catch (Exception ignore) {
                // 配置文件读坏就退回默认值，不让程序起不来
            } finally {
                try { in.close(); } catch (Exception ignore) { }
            }
        }
        host = pick("DB_HOST", p.getProperty("db.host"), host);
        port = pick("DB_PORT", p.getProperty("db.port"), port);
        database = pick("DB_NAME", p.getProperty("db.name"), database);
        user = pick("DB_USER", p.getProperty("db.user"), user);
        password = pick("DB_PASSWORD", p.getProperty("db.password"), password);
        params = pick("DB_PARAMS", p.getProperty("db.params"), params);
    }

    private static String pick(String envName, String fileValue, String fallback) {
        String env = System.getenv(envName);
        if (env != null && !env.trim().isEmpty()) return env.trim();
        if (fileValue != null && !fileValue.trim().isEmpty()) return fileValue.trim();
        return fallback;
    }

    private static String url(String dbName) {
        return "jdbc:sqlserver://" + host + ":" + port + ";databaseName=" + dbName + ";" + params;
    }

    // 库不存在就按配置的名字建一个。建库要连 master，账号没有建库权限时这里会失败，
    // 但不影响“库已经存在”的情况，后面连接目标库时会给出真实原因
    private static void createDatabaseIfAbsent() {
        if (!database.matches("[A-Za-z0-9_]+")) return;
        try (Connection c = DriverManager.getConnection(url("master"), user, password);
             Statement s = c.createStatement()) {
            s.execute("IF DB_ID(N'" + database + "') IS NULL CREATE DATABASE [" + database + "]");
        } catch (SQLException ignore) {
            // 没有建库权限或连不上 master 时跳过，交给后面的连接报错
        }
    }

    // 表不存在就按 sql/plant_db.sql 的结构补建，只补不改，不会碰到已有数据
    private static void createTablesIfAbsent() throws SQLException {
        String userTable =
                "IF OBJECT_ID('dbo.[user]','U') IS NULL "
                + "CREATE TABLE dbo.[user] ("
                + "id INT IDENTITY(1,1) PRIMARY KEY, "
                + "username NVARCHAR(50) NOT NULL UNIQUE, "
                + "password NVARCHAR(100) NOT NULL, "
                + "create_time DATETIME NOT NULL DEFAULT GETDATE())";

        String plantTable =
                "IF OBJECT_ID('dbo.plant','U') IS NULL "
                + "CREATE TABLE dbo.plant ("
                + "id INT PRIMARY KEY, "
                + "cn_name NVARCHAR(100) NOT NULL, "
                + "latin_name NVARCHAR(200) NOT NULL, "
                + "aliases NVARCHAR(500) NULL, "
                + "kingdom NVARCHAR(100) NOT NULL, "
                + "phylum NVARCHAR(100) NOT NULL, "
                + "klass NVARCHAR(100) NOT NULL, "
                + "[order] NVARCHAR(100) NOT NULL, "
                + "family NVARCHAR(100) NOT NULL, "
                + "genus NVARCHAR(100) NOT NULL, "
                + "species NVARCHAR(200) NOT NULL, "
                + "distribution NVARCHAR(MAX) NULL, "
                + "habit NVARCHAR(MAX) NULL, "
                + "image_path NVARCHAR(300) NULL, "
                + "full_vec NVARCHAR(MAX) NULL)";

        String idxCn = "IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name='idx_plant_cn_name') "
                + "CREATE INDEX idx_plant_cn_name ON dbo.plant(cn_name)";
        String idxLatin = "IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name='idx_plant_latin_name') "
                + "CREATE INDEX idx_plant_latin_name ON dbo.plant(latin_name)";
        String idxTax = "IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name='idx_plant_taxonomy') "
                + "CREATE INDEX idx_plant_taxonomy ON dbo.plant(kingdom, phylum, klass, [order], family, genus)";

        String[] ddl = {userTable, plantTable, idxCn, idxLatin, idxTax};
        try (Connection c = DriverManager.getConnection(url(database), user, password);
             Statement s = c.createStatement()) {
            for (String sql : ddl) s.execute(sql);
        }
    }
}
