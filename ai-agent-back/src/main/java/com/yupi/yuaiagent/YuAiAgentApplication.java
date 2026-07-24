package com.yupi.yuaiagent;

import org.springframework.ai.autoconfigure.vectorstore.pgvector.PgVectorStoreAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

// 已废弃向量数据库（PgVector），改为以读取本地文件为主，排除数据源与 PgVector 自动配置
@SpringBootApplication(exclude = {
        DataSourceAutoConfiguration.class,
        PgVectorStoreAutoConfiguration.class
})
public class YuAiAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(YuAiAgentApplication.class, args);
    }

}
