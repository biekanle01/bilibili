package com.example.backend.generator;

import com.baomidou.mybatisplus.generator.FastAutoGenerator;

/**
 * MyBatis-Plus 代码生成入口（仅开发期使用）。
 * <p>
 * 默认不覆盖已存在文件，可安全重复执行；业务方法、复杂 SQL 与特殊校验需人工维护。
 * 运行前需先启动本地 MySQL 并执行 Flyway 迁移。
 */
public final class CodeGenerator {

    private static final String JDBC_URL = "jdbc:mysql://localhost:3306/bilibili"
            + "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
            + "&useSSL=false&allowPublicKeyRetrieval=true";
    private static final String USERNAME = "root";
    private static final String PASSWORD = "root";
    private static final String AUTHOR = "backend";

    private CodeGenerator() {
    }

    public static void main(String[] args) {
        String projectPath = System.getProperty("user.dir");
        FastAutoGenerator.create(JDBC_URL, USERNAME, PASSWORD)
                .globalConfig(builder -> builder
                        .author(AUTHOR)
                        .outputDir(projectPath + "/src/main/java")
                        .disableOpenDir())
                .packageConfig(builder -> builder
                        .parent("com.example.backend")
                        .entity("entity")
                        .mapper("mapper")
                        .service("service")
                        .serviceImpl("service.impl")
                        .controller("controller")
                        .xml("mapper"))
                .strategyConfig(builder -> {
                    builder.addInclude("video");
                    builder.entityBuilder()
                            .enableLombok()
                            .logicDeleteColumnName("is_deleted");
                    builder.controllerBuilder().enableRestStyle();
                    builder.mapperBuilder().enableBaseResultMap().enableBaseColumnList();
                })
                .execute();
    }
}
