# AI 智能体应用

一个基于 Spring AI 和 LangChain4j 开发的智能 AI 应用，支持多轮对话、RAG 知识库问答、工具调用、MCP 服务集成和 ReAct 智能体自主规划能力。

## 项目简介

本项目是一个全栈 AI 应用，包含：

- **恋爱大师应用**：基于 AI 大模型的情感咨询助手，支持多轮对话、知识库增强问答、自主调用工具完成任务
- **自主规划智能体（Manus）**：基于 ReAct 模式的智能体，可利用网页搜索、资源下载、PDF 生成等工具自主规划并完成复杂任务

## 核心功能

### 1. AI 对话能力
- 多轮对话上下文管理
- 基于文件的会话记忆持久化
- 自定义拦截器和 Advisor

### 2. RAG 知识库
- 支持自定义文档加载
- 向量化存储（PGVector）
- 查询重写和多查询扩展
- 上下文增强检索

### 3. 工具调用（Tool Calling）
- 网页搜索工具
- 网页抓取工具
- 图片搜索工具（通过 MCP）
- 地图查询工具（通过 MCP）
- 文件操作工具
- PDF 生成工具
- 资源下载工具

### 4. MCP 模型上下文协议
- 支持 SSE 和 STDIO 两种模式
- 自定义 MCP Server 开发（图片搜索服务）
- 第三方 MCP Server 集成（高德地图）

### 5. ReAct 智能体
- 自主推理和行动规划
- 工具选择和参数生成
- 任务执行和结果反思
- 多步骤任务完成

## 技术栈

### 后端
- Java 21 + Spring Boot 3.4.4
- Spring AI 1.0.0-M6 + Spring AI Alibaba
- LangChain4j
- 阿里云百炼/灵积大模型（DashScope）
- PGVector 向量数据库
- Kryo 序列化
- Jsoup 网页抓取
- iText PDF 生成
- Knife4j 接口文档

### 前端
- Vue 3 + Vite
- Ant Design Vue
- Axios
- Vue Router

## 快速开始

### 环境要求

- JDK 21+
- Node.js 16+
- Maven 3.6+
- PostgreSQL 14+（如使用向量数据库）

### 后端配置

1. **克隆项目**
```bash
git clone https://github.com/coldmist-Luo15/ai-agent-manus.git
cd ai-agent-manus
```

2. **配置 API 密钥**

创建本地配置文件 `ai-agent-back/src/main/resources/application-local.yml`：

```yaml
spring:
  ai:
    dashscope:
      api-key: sk-your-dashscope-api-key-here
      chat:
        options:
          model: qwen-max
    mcp:
      client:
        sse:
          connections:
            server1:
              url: http://localhost:8127

search-api:
  api-key: your-search-api-key-here
```

3. **配置 MCP 工具密钥**（可选）

如需使用图片搜索和地图服务，需配置：

- 图片搜索：修改 `ai-mcp/src/main/java/com/yupi/yuaimcp/tools/ImageSearchTool.java` 中的 Pexels API Key
- 高德地图：修改 `src/main/resources/mcp-server.json` 中的 `AMAP_MAPS_API_KEY`

4. **启动后端**

```bash
cd ai-agent-back
mvn clean install
mvn spring-boot:run
```

主应用将运行在 `http://localhost:8124`

5. **启动 MCP Server**（可选）

```bash
cd ai-agent-back/ai-mcp
mvn spring-boot:run
```

MCP 服务将运行在 `http://localhost:8127`

### 前端配置

1. **安装依赖**
```bash
cd ai-agent-frontend
npm install
```

2. **启动开发服务器**
```bash
npm run dev
```

前端将运行在 `http://localhost:5173`

3. **构建生产版本**
```bash
npm run build
```

### API 密钥申请

- **阿里云灵积（DashScope）**：https://dashscope.aliyuncs.com/
- **SearchAPI**：https://www.searchapi.io/
- **Pexels API**：https://www.pexels.com/api/
- **高德地图 API**：https://lbs.amap.com/

## 项目结构

```
ai-agent-manus/
├── ai-agent-back/          # 后端主应用
│   ├── src/main/java/
│   │   └── com/yupi/yuaiagent/
│   │       ├── agent/         # 智能体实现
│   │       ├── app/           # 应用层
│   │       ├── controller/    # 控制器
│   │       ├── tools/         # 工具集
│   │       ├── rag/           # RAG 相关
│   │       └── demo/          # 示例代码
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   ├── application-local.yml  # 本地配置（不提交）
│   │   └── mcp-server.json        # MCP 服务配置
│   └── ai-mcp/             # MCP Server 子模块
│       └── src/main/java/
│           └── com/yupi/yuaimcp/
│               └── tools/     # MCP 工具
└── ai-agent-frontend/      # 前端应用
    ├── src/
    │   ├── components/        # 组件
    │   ├── pages/             # 页面
    │   ├── api/               # API 接口
    │   └── router/            # 路由
    └── package.json
```

## 接口文档

启动后端后，访问 Knife4j 接口文档：

```
http://localhost:8124/api/doc.html
```

## 核心组件说明

### 智能体类型

1. **ToolCallAgent**：基础工具调用智能体，支持单次工具调用
2. **ReActAgent**：推理-行动智能体，支持多步骤自主规划
3. **YuManus**：增强版 ReAct 智能体，针对复杂任务优化

### RAG 组件

- `LoveAppDocumentLoader`：文档加载器
- `LoveAppVectorStoreConfig`：向量存储配置
- `LoveAppRagCustomAdvisorFactory`：自定义 RAG Advisor
- `QueryRewriter`：查询重写器
- `MyKeywordEnricher`：关键词增强

### 工具集

- `WebSearchTool`：网页搜索
- `WebScrapingTool`：网页内容抓取
- `PDFGenerationTool`：PDF 文档生成
- `ResourceDownloadTool`：网络资源下载
- `FileOperationTool`：文件系统操作
- `ImageSearchTool`：图片搜索（MCP）

## 使用示例

### 1. 基础对话

访问前端页面，选择"恋爱大师"应用，输入问题即可开始对话。

### 2. 知识库问答

在对话中询问恋爱相关问题，系统会自动从知识库检索相关内容进行回答。

### 3. 工具调用

示例：
```
请帮我搜索一下"浪漫约会地点推荐"
```

### 4. 智能体规划

访问"Manus 智能体"页面，输入复杂任务：
```
请帮我制定一个周末约会计划，包括：
1. 搜索城市内适合约会的地方
2. 查询相关信息
3. 生成一份详细的约会计划 PDF
```

## 开发指南

### 添加自定义工具

1. 在 `tools` 包下创建工具类
2. 使用 `@Tool` 注解标注方法
3. 在 `ToolRegistration` 中注册工具

示例：
```java
@Service
public class CustomTool {
    @Tool(description = "自定义工具描述")
    public String execute(@ToolParam(description = "参数描述") String param) {
        // 工具逻辑
        return "result";
    }
}
```

### 开发 MCP Server

参考 `yu-ai-mcp` 子模块：

1. 创建 Spring Boot 应用
2. 添加 MCP Server 依赖
3. 实现工具类并使用 `@Tool` 注解
4. 配置 SSE 或 STDIO 模式

## 部署

### Docker 部署（推荐）

```bash
# 构建后端镜像
cd ai-agent-back
docker build -t ai-agent-backend .

# 构建前端镜像
cd ai-agent-frontend
npm run build
docker build -t ai-agent-frontend .

# 使用 docker-compose 启动
docker-compose up -d
```

### Serverless 部署

项目支持部署到阿里云函数计算等 Serverless 平台，具体配置参考云平台文档。

## 常见问题

### 1. API Key 配置错误

确保 `application-local.yml` 文件存在且配置正确，该文件不会被 Git 跟踪。

### 2. MCP Server 连接失败

检查 MCP Server 是否启动，端口是否正确（默认 8127）。

### 3. 向量数据库连接问题

如不使用 RAG 功能，可在代码中注释相关配置。

## 许可证

本项目采用 MIT 许可证。

## 联系方式

如有问题或建议，欢迎提交 Issue 或 Pull Request。

---

**注意**：本项目仅供学习交流使用，请勿用于商业用途。使用第三方 API 服务时请遵守相应的服务条款。
