# NgaAir

面向 [bbs.nga.cn](https://bbs.nga.cn/) 的**轻量**第三方安卓客户端，用 Kotlin + Jetpack Compose 编写。

目标是：**体积小、占内存少、打开快**，先把看帖、回帖等常用流程做好，不做臃肿的全家桶。

**非官方项目**，与 NGA / 178 无隶属关系。

## 反馈 / 赞助

- 爱发电：https://ifdian.net/a/PremadeGroupBoard
- 邮件：2579715@qq.com

## 截图

<p>
  <img src="docs/screenshots/1.jpg" width="300" alt="截图1" />
  <img src="docs/screenshots/2.jpg" width="300" alt="截图2" />
  <img src="docs/screenshots/3.jpg" width="300" alt="截图3" />
  <img src="docs/screenshots/4.jpg" width="300" alt="截图4" />
  <img src="docs/screenshots/5.jpg" width="300" alt="截图5" />
</p>

## 功能

轻量向：优先看帖、回帖与常用社区流程，不做臃肿全家桶。

- **登录**：网页登录，Cookie 会话
- **社区**：版块列表 / 宫格，收藏与最近访问，分区可折叠
- **帖子**：列表与详情（楼层、引用、图片；帖内可先看缩略图再点开大图）
- **互动**：回帖、引用回复、赞踩、只看楼主、收藏本帖
- **搜索**：版块内搜索
- **消息**：短消息、系统通知
- **我的**：资料、签到、收藏帖、关注/黑名单、浏览历史
- **设置**：账号、缓存清理、深浅色主题、字号、列表偏好等

## 构建

JDK 17+、Android SDK。调试包：

```powershell
.\gradlew.bat :app:assembleDebug
```

正式包见 `keystore.properties.example`（复制为 `keystore.properties` 后 `.\gradlew.bat :app:assembleRelease`）。签名文件勿提交。

## 包名

`com.ngaair.client`
