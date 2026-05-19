# JTT808 协议解析与演示控制台

> 基于 **中国交通行业标准 JT/T 808**（道路运输车辆卫星定位系统终端通信协议）的解析与封装库，附带一个可视化演示控制台，方便给非技术同事演示协议工作原理。

本项目源于 [InCar/rooster-datapack-JTT808](https://github.com/InCar/rooster-datapack-JTT808)，在原库基础上新增 Spring Boot 演示后端、前端控制台、字节高亮拆解等可视化功能。

---

## 这个项目是干什么的？

想象一辆货车、公交车或网约车，车上装了一个 **GPS 定位终端**（俗称"黑匣子"）。这个终端会不断地向云端平台发送数据：车在哪里、速度多少、有没有超速、驾驶员是谁……

但这些数据不是普通文字，而是按照国家标准打包成的**二进制报文**，就像摩尔斯电码一样，普通系统看不懂。

**这个项目的价值就在于：把这些"天书"翻译成计算机能读懂的结构化数据，反过来也能把平台指令"翻译"回设备能执行的二进制命令。**

所遵循的国家标准为：**JT/T 808-2011/2013**（道路运输车辆卫星定位系统终端通信协议）。

---

## 核心功能

### 上行解析：设备 → 平台（读懂车辆发来的数据）

车辆终端通过 TCP 网络发来的原始字节流，经过本库解析后，可以还原出以下信息：

| 消息类型 | 说明 |
|---|---|
| 位置信息上报 | 经纬度、速度、方向、海拔、时间 |
| 终端注册 | 车牌号、设备型号、SIM 卡号等 |
| 终端心跳 | 确认设备在线 |
| 驾驶员信息 | 驾驶员姓名、证件号等 |
| 报警信息 | 超速、疲劳驾驶、紧急报警等 |
| CAN 总线数据 | 发动机转速、油耗等车辆内部数据 |
| 多媒体数据 | 车载摄像头拍摄的图片 |
| 批量位置上报 | 一次性上传多条历史轨迹点 |

### 下行指令：平台 → 设备（向车辆发送控制命令）

平台可以向车辆终端下发以下指令：

| 指令类型 | 说明 |
|---|---|
| 查询位置 | 主动获取当前车辆位置 |
| 临时位置跟踪 | 指定时间内高频上报位置 |
| 发送文字消息 | 向车载屏幕推送文字通知 |
| 电话回拨 | 触发终端拨打指定电话 |
| 车辆控制 | 远程断油断电（需授权） |
| 电子围栏管理 | 设置/删除圆形、矩形、多边形区域 |
| 路线设置 | 下发行驶路线及偏航提醒规则 |
| 摄像头拍照 | 远程触发车载摄像头拍摄 |
| 固件升级 | 远程推送终端程序更新包 |
| 参数配置 | 设置心跳间隔、服务器地址等参数 |

---

## 🚀 一键启动演示

```bash
git clone https://github.com/Sukiewang1994/JTT808.git
cd JTT808
./run.sh
```

启动后浏览器访问：**<http://localhost:8080>**

> 要求：JDK 8 或以上。首次启动会自动下载 Gradle 和依赖（已配置国内镜像，国内可用）。
> 看到 `Started DemoApplication in X seconds` 即代表启动成功；Gradle 进度条停在 88% 是正常的（bootRun 是常驻任务）。

---

## 🎬 演示控制台包含 4 个 Tab

| Tab | 功能 |
|---|---|
| **🎬 演示说明** | 用调度员/司机对话类比讲清楚上下行的关系，含场景类比、消息 ID 命名规律、请求-应答配对、完整时序图、字节逐段解读 |
| **↑ 上行解析** | 粘贴 / 一键填充示例报文（北京正常 / 上海超速 / 广州 ACC 关），实时解析为经纬度、速度、方向、报警等结构化字段 |
| **↓ 下行指令** | 输入终端手机号 → 生成可直接通过 TCP 发送的位置查询指令（0x8201），配"通俗解读"卡片说明指令含义 |
| **📖 协议说明** | JT/T 808 报文整体结构图、转义规则、数据类型约定、消息 ID 速查 |

### 演示亮点

- 🎯 **字节高亮拆解** — 悬停字段表的任意一行，下方对应字节自动变黄高亮，"哪些字节代表什么"一目了然
- 💬 **通俗解读** — 每条生成的指令都配有大白话翻译："平台对车辆说：13300312707，请上报当前位置！"
- 🎨 **现代专业浅色 UI** — 参考阿里云控制台风格，干净稳重，适合现场演示给领导
- ⚡ **示例报文一键填充** — 内置 3 个典型场景，无需手动输入

---

## 📐 项目整体框架

```
                                浏览器（前端单页）
                              │   ↕  REST API (JSON)
                              ▼
              ┌───────────────────────────────────┐
              │   Spring Boot Web 层（demo 包）     │
              │   - JTT808Controller (REST)        │
              │   - JTT808DemoService              │
              │   - DTO (FieldSegment / Result)    │
              └───────────────────────────────────┘
                              │
                              ▼
              ┌───────────────────────────────────┐
              │   JTT808 协议库（来自 rooster）     │
              │   - DataParserJTT808 (上行解析)    │
              │   - CommandFactoryJTT808 (下行)    │
              │   - JTT808DataPackUtil             │
              └───────────────────────────────────┘
                              │
                              ▼
              ┌───────────────────────────────────┐
              │   rooster-shared（基础设施）        │
              │   - 接口定义 (IDataParser 等)      │
              │   - 60+ 数据实体 (DataPackPosition │
              │     /Alarm/Object/...)             │
              └───────────────────────────────────┘
```

### 数据流（以一次"位置查询"为例）

```
1. 用户在前端点击"生成指令"
       │ POST /api/jtt808/command/query-position
       ▼
2. JTT808Controller 接收请求
       │
       ▼
3. JTT808DemoService 调用 CommandFactoryJTT808
       │
       ▼
4. CommandFactoryJTT808 构造 0x8201 报文（来自原库）
       │
       ▼
5. Service 计算字节偏移、字段说明，组装响应
       │
       ▼
6. 前端渲染：hex 字节流 + 字段表 + 通俗解读卡片
```

### 目录结构

```
JTT808/
├── run.sh                      # 一键启动脚本
├── build.gradle                # Gradle 配置（含 Spring Boot）
├── gradlew                     # Gradle 包装器
│
├── src/main/java/com/incarcloud/rooster/
│   ├── datapack/               # 【协议库】上下行解析与指令封装
│   │   ├── DataParserJTT808.java
│   │   └── CommandFactoryJTT808.java
│   ├── util/JTT808DataPackUtil.java
│   └── demo/                   # 【演示】Spring Boot Web 层
│       ├── DemoApplication.java
│       ├── controller/JTT808Controller.java
│       ├── service/JTT808DemoService.java
│       └── dto/ (FieldSegment / ParseResult / CommandResult …)
│
├── src/main/resources/
│   ├── application.yml         # 端口、日志配置
│   └── static/                 # 【前端】单页应用
│       ├── index.html          # 4 个 Tab 页面
│       ├── styles.css          # 阿里云风格浅色主题
│       └── app.js              # 解析/构造/字节高亮交互
│
└── rooster-shared/             # 【基础设施】数据实体与接口定义
    └── src/main/java/...
```

---

## 💻 直接使用协议库（不通过 Web 演示）

### 解析上行报文

```java
import com.incarcloud.rooster.datapack.*;
import io.netty.buffer.*;

// 模拟从 TCP 收到的原始 JT/T 808 报文（位置信息上报）
byte[] rawData = {
    0x7E,                                          // 帧头
    0x02, 0x00,                                    // 消息 ID（0x0200 = 位置上报）
    0x00, 0x3C,                                    // 消息体长度
    0x01, 0x33, 0x00, 0x31, 0x27, 0x07,           // 终端手机号（SIM 卡号）
    0x02, (byte)0xA8,                              // 流水号
    // ... 位置数据
    0x7E                                           // 帧尾
};

IDataParser parser = new DataParserJTT808();
ByteBuf buf = Unpooled.wrappedBuffer(rawData);

List<DataPack> packs = parser.extract(buf);
for (DataPack pack : packs) {
    for (DataPackTarget target : parser.extractBody(pack)) {
        System.out.println("消息类型：" + target.getTarget());
        System.out.println("数据内容：" + target.getDataPackObject());
    }
}
```

### 构造下行指令

```java
import com.incarcloud.rooster.datapack.CommandFactoryJTT808;
import com.incarcloud.rooster.gather.cmd.*;

CommandFactory factory = new CommandFactoryJTT808();
String terminalPhone = "013300312707";

// 示例 1：查询车辆位置
ByteBuf cmd1 = factory.createCommand(
    CommandType.QUERY_POSITION,
    new Object[]{terminalPhone}
);

// 示例 2：向司机屏幕发送文字通知
ByteBuf cmd2 = factory.createCommand(
    CommandType.SEND_TEXT,
    new Object[]{terminalPhone, 1, "注意：前方施工，请减速慢行！"}
);

// 示例 3：临时高频跟踪（每 10 秒，持续 30 秒）
ByteBuf cmd3 = factory.createCommand(
    CommandType.TRACKING_POSITION,
    new Object[]{terminalPhone, 10, 30000}
);

// 把字节流通过 TCP 发送给终端
```

---

## 📋 支持的消息类型一览

### 终端上行消息（设备发给平台）

| 消息 ID | 消息名称 |
|---|---|
| 0x0001 | 终端通用应答 |
| 0x0002 | 终端心跳 |
| 0x0100 | 终端注册 |
| 0x0102 | 终端鉴权 |
| **0x0200** | **位置信息汇报**（演示包含） |
| 0x0201 | 位置信息查询应答 |
| 0x0500 | 车辆控制应答 |
| 0x0700 | 行驶记录仪数据上传 |
| 0x0704 | 定位数据批量上传 |
| 0x0705 | CAN 总线数据上传 |
| 0x0800 | 多媒体事件信息上传 |
| 0x0900 | 数据上行透传 |

### 平台下行指令（平台发给设备）

| 指令 ID | 指令名称 |
|---|---|
| 0x8001 | 平台通用应答 |
| 0x8100 | 终端注册应答 |
| 0x8103 | 设置终端参数 |
| **0x8201** | **位置信息查询**（演示包含） |
| 0x8202 | 临时位置跟踪控制 |
| 0x8300 | 文本信息下发 |
| 0x8400 | 电话回拨 |
| 0x8500 | 车辆控制 |
| 0x8600 | 设置圆形区域（电子围栏） |
| 0x8604 | 设置多边形区域（电子围栏） |
| 0x8606 | 设置路线 |
| 0x8801 | 摄像头立即拍摄 |
| 0x8A00 | 平台 RSA 公钥下发 |

---

## 🛠 技术栈

| 层 | 技术选型 |
|---|---|
| 后端 | Spring Boot 2.7.18, Java 8+ |
| 协议库 | Netty ByteBuf, SLF4J |
| 前端 | 原生 HTML/CSS/JS（无构建步骤） |
| 构建 | Gradle 7.6.4（含 wrapper） |
| 数据格式 | JT/T 808-2013.1（道路运输车辆卫星定位系统终端通信协议） |

---

## 📌 适用场景

- 道路运输企业车辆监控平台开发
- 网约车、货运物流、公交调度系统建设
- 符合交通部合规要求的车联网接入层开发
- JT/T 808 协议学习、教学与演示

---

## 致谢

协议解析与指令封装核心代码来自 [InCar/rooster-datapack-JTT808](https://github.com/InCar/rooster-datapack-JTT808) 项目，本项目在其基础上新增了 Web 演示控制台。
