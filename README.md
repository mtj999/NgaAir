# NgaAir

第三方 NGA 论坛安卓客户端（[bbs.nga.cn](https://bbs.nga.cn/)）· Kotlin + Jetpack Compose。

**非官方项目**，与 NGA / 178 无隶属关系。

## 截图

<p>
  <img src="docs/screenshots/1.jpg" width="240" alt="截图1" />
  <img src="docs/screenshots/2.jpg" width="240" alt="截图2" />
  <img src="docs/screenshots/3.jpg" width="240" alt="截图3" />
  <img src="docs/screenshots/4.jpg" width="240" alt="截图4" />
  <img src="docs/screenshots/5.jpg" width="240" alt="截图5" />
</p>

## 功能（起步）

- 网页登录（Cookie 会话）
- 版块列表 / 收藏
- 帖子列表与详情（楼层、引用、图片）
- 设置（账号、缓存、深浅色主题）

## 构建

需要 JDK 17+ 与 Android SDK。

```powershell
.\gradlew.bat :app:assembleDebug
```

正式包签名：复制 `keystore.properties.example` 为 `keystore.properties`，按说明生成 `.jks` 后：

```powershell
.\gradlew.bat :app:assembleRelease
```

`keystore.properties` 与 `*.jks` 已在 `.gitignore` 中，请勿提交。

## 包名

`com.ngaair.client`
