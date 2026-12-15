# 橘子简历 · 后端服务

> 基于 Spring Boot 3.5 + Java 25 + LangChain4j 的简历管理与 AI 求职助手后端。

## ✨ 功能特性

- 🔐 邮箱验证码注册登录、JWT 无状态鉴权
- 📄 简历 CRUD + PDF 智能解析为结构化简历 JSON
- 💬 AI 对话助手（SSE 流式回复、工具调用读取简历上下文）
- 🎤 AI 模拟面试（出题 → 答题 → 综合评分全流程流式）
- 📋 求职看板（投递记录管理、状态流转、统计面板）

## 🛠 技术栈

Spring Boot 3.5 | Java 25 | LangChain4j | MyBatis-Plus | MySQL | Redis | JJWT | SpringDoc

## 🚀 快速开始

### 环境要求

JDK 25、Maven 3.9+、MySQL 8.x、Redis 6+、OpenAI 兼容的大模型 API Key（默认 DeepSeek）

### 启动

```bash
# 1. 创建数据库并导入表结构
mysql -e "CREATE DATABASE orange_resume CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
mysql orange_resume < src/main/resources/sql/init.sql

# 2. 配置环境变量
cp .env.example .env.local   # 填入 DB、Redis、OpenAI API Key、SMTP 等

# 3. 运行
mvn spring-boot:run
```

### 访问

| 用途 | 地址 |
| --- | --- |
| 接口根路径 | `http://localhost:8080/api` |
| Swagger UI | `http://localhost:8080/api/docs` |

## 📁 项目结构

```
src/main/java/com/orange/resume/
├── ai/              # AI 能力层（对话助手、模拟面试、数据库记忆）
├── common/          # 通用组件（异常、响应体、常量、限流注解）
├── config/          # Security / MyBatis-Plus / OpenAPI / JWT 等配置
├── controller/      # REST 控制器
├── handler/         # 全局异常处理、MyBatis 字段自动填充
├── mapper/          # MyBatis-Plus Mapper
├── pojo/            # DTO / Entity / VO / Enum
├── security/        # JWT 过滤器、Token 生成器
├── service/         # 业务接口及实现
└── utils/           # SSE、时间、HMAC 工具

src/main/resources/
├── mapper/          # MyBatis XML（复杂 SQL）
├── prompts/         # 大模型提示词模板
└── application.yml
```