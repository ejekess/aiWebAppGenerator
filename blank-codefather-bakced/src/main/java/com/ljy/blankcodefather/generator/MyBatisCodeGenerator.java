package com.ljy.blankcodefather.generator;

import cn.hutool.core.lang.Dict;
import cn.hutool.setting.yaml.YamlUtil;
import com.mybatisflex.codegen.Generator;
import com.mybatisflex.codegen.config.GlobalConfig;
import com.zaxxer.hikari.HikariDataSource;


import java.util.Map;

public class MyBatisCodeGenerator {

    private static final String[] TABLE_NAMES = {"conversation_turn"};

    public static void main(String[] args) {

        // 生成数据源信息
        Dict dict = YamlUtil.loadByPath("application.yml");
        Map<String, Object> dataSourceConfig = dict.getByPath("spring.datasource");
        String url = String.valueOf(dataSourceConfig.get("url"));
        String username = String.valueOf(dataSourceConfig.get("username"));
        String password = String.valueOf(dataSourceConfig.get("password"));

        // 生成数据源信息
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(url);
        dataSource.setUsername(username);
        dataSource.setPassword(password);

        // 配置内容
        GlobalConfig globalConfig = createGlobalConfig();

        Generator generator = new Generator(dataSource, globalConfig);
        generator.generate();


    }

    // 详细配置
    private static GlobalConfig createGlobalConfig() {
        GlobalConfig globalConfig = new GlobalConfig();
        globalConfig.getPackageConfig()
                .setBasePackage("com.ljy.blankcodefather.genresult");
        globalConfig.getStrategyConfig().setGenerateTable(TABLE_NAMES)
                .setLogicDeleteColumn("is_deleted");

        // 设置生成entity 并启用lombok
        globalConfig.enableEntity().setWithLombok(true).setJdkVersion(21);

        // 设置生成mapper
        globalConfig.enableMapper();
        globalConfig.enableMapperXml();

        // 设置生成service
        globalConfig.enableService();
        globalConfig.enableServiceImpl();

        // 设置生成controller
        globalConfig.enableController();

        // 设置生成时间和字符串为空
        globalConfig.getJavadocConfig()
                .setAuthor("blank for ljy")
                .setSince("");


        return globalConfig;
    }
}
