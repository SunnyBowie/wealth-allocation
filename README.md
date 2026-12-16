# 智能个人资产配置与基金定投推荐系统

> 面向个人投资者的财富管理平台，基于 **马科维茨均值-方差模型** 与 **均线偏离度智能定投策略**，提供风险测评、多账户资产管理、资产配置建议与定投回测模拟。

## ✨ 核心功能

1. **风险测评问卷**：10 道风险测评题目构建用户投资画像，划分稳健型 / 平衡型 / 成长型 / 进取型四级风险等级。
2. **多账户资产管理**：管理现金、股票、基金、固收四类资产账户，实时统计总资产与分类占比。
3. **行情看板（实时同步）**：接入腾讯财经行情 API，展示 13 类资产的 K 线走势；每次启动增量同步、运行期间定时同步，保证客户看到最新行情。
4. **资产配置建议（马科维茨模型）**：
   - 基于历史价格计算年化收益与协方差矩阵；
   - 使用二次规划求解不同目标收益下的最小方差组合，绘制**有效前沿**；
   - 根据用户风险偏好生成最优持仓权重，并计算夏普比率。
5. **智能定投模拟**：对比「普通定投」与「均线偏离度智能定投」的历史收益率差异。

## 🛠 技术栈

| 层次 | 技术 |
|------|------|
| 后端 | Spring Boot 2.7 + Spring Data JPA |
| 算法 | Apache Commons Math 3.6（矩阵运算与最优化） |
| 数据库 | MySQL 8.0 |
| 数据源 | 腾讯财经行情 API（历史日K线，前复权） |
| 前端 | HTML + CSS + JavaScript + ECharts 5 |
| 接口文档 | Swagger / OpenAPI 3 (springdoc) |
| 其他 | Lombok、统一响应体、全局异常处理 |

## 📁 项目结构

```
src/main/java/com/wealth/
├── WealthApplication.java        # 启动入口
├── config/                       # 配置（Swagger、CORS、数据初始化）
├── controller/                   # REST 控制器
├── service/                      # 业务接口
│   └── impl/                     # 业务实现（含马科维茨、定投算法）
├── repository/                   # 数据访问层
├── entity/                       # 实体类
├── dto/                          # 请求对象
├── vo/                           # 响应对象
├── common/                       # 统一响应体
└── exception/                    # 异常处理

src/main/resources/
├── application.yml               # 应用配置
├── db/init.sql                   # 数据库初始化脚本
└── static/                       # 前端静态资源（index.html + ECharts）
```

## 🚀 快速开始

### 1. 环境准备
- JDK 11+
- Maven 3.6+
- MySQL 8.0

### 2. 数据库配置
1. 创建数据库：`CREATE DATABASE wealth_db DEFAULT CHARSET utf8mb4;`
2. 修改 `src/main/resources/application.yml` 中的数据库账号密码。

### 3. 启动
```bash
mvn spring-boot:run
```

启动后访问：
- 前端页面：http://localhost:8080/
- 接口文档（Swagger）：http://localhost:8080/swagger-ui.html

### 4. 数据说明
系统首次启动时，会**通过腾讯财经 API 拉取近 5 年的真实历史行情数据**（前复权日K线），覆盖以下 13 类资产：

| 类别 | 资产 | 代码 |
|------|------|------|
| 宽基指数 | 沪深300指数 | 000300 |
| 宽基指数 | 中证500指数 | 000905 |
| 宽基指数 | 上证50指数 | 000016 |
| 成长指数 | 创业板指 | 399006 |
| 个股 | 贵州茅台 | 600519 |
| 宽基ETF | 沪深300ETF | 510300 |
| 宽基ETF | 中证500ETF | 510500 |
| 行业ETF | 证券ETF | 512880 |
| 行业ETF | 银行ETF | 512800 |
| 商品ETF | 黄金ETF | 518880 |
| 海外QDII | 纳指ETF | 513100 |
| 债券 | 国债ETF | 511010 |
| 货币 | 华宝添益（货币ETF） | 511990 |

> 数据源：`https://web.ifzq.gtimg.cn/appstock/app/fqkline/get`（腾讯财经历史日K线接口）。
> 系统内置请求限速，避免触发数据源频率限制。若网络不可用导致拉取失败，会自动降级为几何布朗运动生成的模拟数据，保证可演示。

### 行情同步机制

- **启动时增量同步**：每次启动检查各资产最新数据日期，落后则自动补全，已最新则跳过。
- **运行期间定时同步**：每个交易日 15:30（收盘后）自动拉取当日最新行情。
- **手动同步**：调用 `POST /api/market/sync` 可随时手动触发同步。

## 🔌 主要接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/user/register | 用户注册 |
| POST | /api/user/login | 用户登录 |
| GET | /api/market/assets | 查询资产列表 |
| GET | /api/market/kline | 查询K线数据 |
| POST | /api/market/sync | 手动触发行情同步 |
| GET | /api/risk/questionnaire | 获取风险测评问卷 |
| POST | /api/risk/assess | 提交风险测评 |
| GET | /api/risk/latest | 查询最近测评画像 |
| GET | /api/asset/list | 查询资产账户列表 |
| GET | /api/asset/overview | 查询资产概览 |
| POST | /api/asset/create | 新增资产账户 |
| PUT | /api/asset/update | 更新资产账户 |
| DELETE | /api/asset/{id} | 删除资产账户 |
| POST | /api/allocation/advice | 计算配置建议 |
| POST | /api/allocation/advice/risk | 按风险偏好计算配置建议 |
| POST | /api/invest/backtest | 定投回测对比 |
| GET | /api/invest/list | 查询定投历史 |

## 📝 课程相关

本项目为《软件工程综合实践》课程设计，符合课程要求：
- ✅ REST 风格接口
- ✅ 统一响应体处理（`Result<T>`）
- ✅ Lombok
- ✅ Swagger 接口文档
- ✅ 完整的前端页面
- ✅ Git 版本管理
