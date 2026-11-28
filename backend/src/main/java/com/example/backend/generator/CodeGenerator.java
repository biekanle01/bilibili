
package com.example.backend.generator;

import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.config.OutputFile;
import com.baomidou.mybatisplus.generator.config.rules.DbColumnType;
import com.baomidou.mybatisplus.generator.engine.VelocityTemplateEngine;

import java.nio.file.Paths;
import java.sql.Types;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * MyBatis-Plus 代码生成器。
 *
 * 功能：
 * 1. 自动读取 MySQL 数据库中的全部表结构。
 * 2. 自动发现新增业务表。
 * 3. 排除 Flyway 等系统表。
 * 4. 生成 Entity、Mapper、Mapper XML、Service、ServiceImpl。
 * 5. 默认不生成 Controller，避免覆盖现有业务接口。
 * 6. 默认不覆盖已有文件。
 *
 * 使用前：
 * 1. 启动本地 MySQL。
 * 2. 确保数据库已经执行 Flyway 迁移。
 * 3. 配置数据库连接环境变量。
 *
 * 环境变量：
 * DB_URL
 * DB_USERNAME
 * DB_PASSWORD
 *
 * 可选：
 * CODE_AUTHOR
 * CODE_OUTPUT_DIR
 * CODE_INCLUDE_TABLES（逗号分隔；为空时生成除系统表外的全部表）
 * CODE_LOGIC_DELETE_COLUMN（逻辑删除列名，默认 is_deleted；置空则不为字段添加逻辑删除）
 *
 * 仅开发期使用，不参与 Spring Boot 正常启动。
 */
public final class CodeGenerator {

    private static final String DEFAULT_JDBC_URL =
            "jdbc:mysql://localhost:3306/bilibili"
                    + "?useUnicode=true"
                    + "&characterEncoding=utf8"
                    + "&serverTimezone=Asia/Shanghai"
                    + "&useSSL=false"
                    + "&allowPublicKeyRetrieval=true";

    private static final String DEFAULT_USERNAME = "root";

    private static final String DEFAULT_AUTHOR = "backend";

    private static final String PARENT_PACKAGE = "com.example.backend";

    /**
     * 排除的数据库表。
     *
     * 可以根据实际数据库情况继续增加。
     */
    private static final List<String> EXCLUDE_TABLES = List.of(
            "flyway_schema_history"
    );

    /**
     * 默认生成的代码类型。
     *
     * 不生成 Controller，避免生成器覆盖已有业务接口。
     */
    private static final boolean GENERATE_CONTROLLER = false;

    private CodeGenerator() {
    }

    public static void main(String[] args) {

        // 1. 读取数据库连接配置
        String jdbcUrl = getEnv("DB_URL", DEFAULT_JDBC_URL);
        String username = getEnv("DB_USERNAME", DEFAULT_USERNAME);
        String password = getRequiredEnv("DB_PASSWORD");

        // 2. 读取生成配置
        String author = getEnv("CODE_AUTHOR", DEFAULT_AUTHOR);

        String projectPath = System.getProperty("user.dir");

        String outputDir = getEnv(
                "CODE_OUTPUT_DIR",
                Paths.get(projectPath, "src", "main", "java").toString()
        );

        String xmlOutputDir = Paths.get(
                projectPath,
                "src",
                "main",
                "resources",
                "mapper"
        ).toString();

        List<String> includeTables = parseTables(getEnv("CODE_INCLUDE_TABLES", ""));

        String logicDeleteColumn = getEnv("CODE_LOGIC_DELETE_COLUMN", "is_deleted");

        System.out.println("======================================");
        System.out.println("MyBatis-Plus Code Generator");
        System.out.println("======================================");
        System.out.println("Database URL: " + maskPassword(jdbcUrl));
        System.out.println("Database User: " + username);
        System.out.println("Output Directory: " + outputDir);
        System.out.println("XML Directory: " + xmlOutputDir);
        System.out.println("Excluded Tables: " + EXCLUDE_TABLES);
        System.out.println("Included Tables: " + (includeTables.isEmpty() ? "ALL" : includeTables));
        System.out.println("Logic Delete Column: " + logicDeleteColumn);
        System.out.println("Generate Controller: " + GENERATE_CONTROLLER);
        System.out.println("Overwrite Existing Files: false");
        System.out.println("======================================");

        // 3. 连接数据库并自动读取表结构
        FastAutoGenerator.create(jdbcUrl, username, password)

                // 数据类型转换：逻辑删除列 TINYINT 统一映射为 Integer，
                // 与项目现有实体保持一致；其他 TINYINT 仍按默认规则生成 Byte。
                .dataSourceConfig(builder -> builder.typeConvertHandler(
                        (globalConfig, typeRegistry, metaInfo) -> {
                            if (!logicDeleteColumn.isBlank()
                                    && logicDeleteColumn.equalsIgnoreCase(metaInfo.getColumnName())
                                    && metaInfo.getJdbcType() != null
                                    && metaInfo.getJdbcType().TYPE_CODE == Types.TINYINT) {
                                return DbColumnType.INTEGER;
                            }
                            return typeRegistry.getColumnType(metaInfo);
                        }))

                // 全局配置
                .globalConfig(builder -> builder
                        .author(author)
                        .outputDir(outputDir)
                        .disableOpenDir()
                )

                // 包配置
                .packageConfig(builder -> builder
                        .parent(PARENT_PACKAGE)
                        .entity("entity")
                        .mapper("mapper")
                        .service("service")
                        .serviceImpl("service.impl")
                        .controller("controller")
                        .pathInfo(Collections.singletonMap(
                                OutputFile.xml,
                                xmlOutputDir
                        ))
                )

                // 策略配置
                .strategyConfig(builder -> {

                    if (includeTables.isEmpty()) {
                        // 未指定表时自动读取数据库中的所有表，仅排除系统表。
                        builder.addExclude(
                                EXCLUDE_TABLES.toArray(new String[0])
                        );
                    } else {
                        // 指定表时只生成目标表，避免影响其他模块。
                        builder.addInclude(
                                includeTables.toArray(new String[0])
                        );
                    }

                    // Entity
                    var entityBuilder = builder.entityBuilder()
                            .enableLombok();
                    if (!logicDeleteColumn.isBlank()) {
                        entityBuilder.logicDeleteColumnName(logicDeleteColumn);
                    }

                    // Mapper
                    builder.mapperBuilder()
                            .enableBaseResultMap()
                            .enableBaseColumnList();

                    // Service
                    builder.serviceBuilder()
                            .formatServiceFileName("%sService")
                            .formatServiceImplFileName("%sServiceImpl");

                    // Controller 默认关闭
                    if (GENERATE_CONTROLLER) {
                        builder.controllerBuilder()
                                .enableRestStyle();
                    } else {
                        builder.controllerBuilder().disable();
                    }
                })

                // 4. 执行生成
                .templateEngine(new VelocityTemplateEngine())
                .execute();

        System.out.println("======================================");
        System.out.println("Code generation completed.");
        System.out.println("======================================");
    }

    /**
     * 解析逗号分隔的表名配置。
     */
    private static List<String> parseTables(String value) {
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(table -> !table.isEmpty())
                .toList();
    }

    /**
     * 获取环境变量，未设置时使用默认值。
     */
    private static String getEnv(String name, String defaultValue) {
        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            return defaultValue;
        }

        return value.trim();
    }

    /**
     * 获取必填环境变量。
     */
    private static String getRequiredEnv(String name) {
        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing required environment variable: " + name
            );
        }

        return value.trim();
    }

    /**
     * 隐藏 JDBC URL 中可能存在的敏感参数。
     */
    private static String maskPassword(String url) {
        return url.replaceAll(
                "(?i)(password=)[^&]*",
                "$1******"
        );
    }
}
