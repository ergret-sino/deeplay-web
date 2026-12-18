-- 植物百科全书数据库脚本（SQL Server）
-- 用 sa 账号在 SQL Server 中执行本脚本，然后项目即可连接

IF DB_ID('PlantDB') IS NULL
BEGIN
    CREATE DATABASE PlantDB;
END
GO

USE PlantDB;
GO

IF OBJECT_ID('dbo.plant', 'U') IS NOT NULL DROP TABLE dbo.plant;
IF OBJECT_ID('dbo.[user]', 'U') IS NOT NULL DROP TABLE dbo.[user];
GO

CREATE TABLE dbo.[user] (
    id         INT IDENTITY(1,1) PRIMARY KEY,
    username   NVARCHAR(50) NOT NULL UNIQUE,
    password   NVARCHAR(100) NOT NULL,
    create_time DATETIME NOT NULL DEFAULT GETDATE()
);
GO

CREATE TABLE dbo.plant (
    id           INT PRIMARY KEY,                  -- 程序维护的连续编号，用户不可见
    cn_name      NVARCHAR(100) NOT NULL,           -- 中文名（必填）
    latin_name   NVARCHAR(200) NOT NULL,           -- 拉丁名（必填）
    aliases      NVARCHAR(500) NULL,               -- 俗名（顿号拼接，可空）
    kingdom      NVARCHAR(100) NOT NULL,           -- 界
    phylum       NVARCHAR(100) NOT NULL,           -- 门
    klass        NVARCHAR(100) NOT NULL,           -- 纲
    [order]      NVARCHAR(100) NOT NULL,           -- 目
    family       NVARCHAR(100) NOT NULL,           -- 科
    genus        NVARCHAR(100) NOT NULL,           -- 属
    species      NVARCHAR(200) NOT NULL,           -- 种
    distribution NVARCHAR(MAX) NULL,               -- 分布地（可空）
    habit        NVARCHAR(MAX) NULL,               -- 习性（可空）
    image_path   NVARCHAR(300) NULL,               -- 图片路径：image/拉丁名.jpg
    full_vec     NVARCHAR(MAX) NULL                -- 完整档案（名称/俗名/七级分类/分布地/习性）的 bge-m3 向量，AI 查询与删除共用
);
GO

-- 常用查询索引
CREATE INDEX idx_plant_cn_name ON dbo.plant(cn_name);
CREATE INDEX idx_plant_latin_name ON dbo.plant(latin_name);
CREATE INDEX idx_plant_taxonomy ON dbo.plant(kingdom, phylum, klass, [order], family, genus);
GO

PRINT 'PlantDB 建表完成：dbo.[user]、dbo.plant';
GO
