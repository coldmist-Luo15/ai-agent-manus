package com.yupi.yuaiagent.demo.invoke;

/**
 * 仅用于测试获取 API Key
 * 建议：请在 application-local.yml 中配置 API Key，或通过环境变量传入
 */
public interface TestApiKey {

    // 修改为你的 API Key，或从配置文件/环境变量读取
    String API_KEY = "your-dashscope-api-key-here";
}
