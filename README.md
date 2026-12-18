# QuarkMovieTV · 夸克影搜 TV

用电视遥控器选择文件，把夸克分享中的视频和字幕转存到自己的网盘。也可以在手机上输入片名或粘贴分享链接，让投影仪打开文件列表。

**Android 7.0+ · Kotlin · Jetpack Compose · 1.0.1 扫码版**

这是独立开发的第三方客户端，与夸克、极米和豆瓣无隶属关系。项目不托管影视内容。请只处理你有权访问和保存的文件。

## 下载与安装

**[v1.0.1 预发布版](https://github.com/Migo-bot-gogo/QuarkMovieTV/releases/tag/v1.0.1)** 已在极米 Z6X（系统 `5.0.0.30-375`）上实测，手机夸克 App 扫码登录成功。其他机型和系统版本尚未验证。

| 设备情况 | 选择一个文件 |
| --- | --- |
| 能直接打开 APK | [QuarkMovieTV-1.0.1.apk](https://github.com/Migo-bot-gogo/QuarkMovieTV/releases/download/v1.0.1/QuarkMovieTV-1.0.1.apk) |
| 极米文件管理器隐藏 APK | [TV101.apk1](https://github.com/Migo-bot-gogo/QuarkMovieTV/releases/download/v1.0.1/TV101.apk1) |

两个文件内容相同，可用 [SHA-256 校验文件](https://github.com/Migo-bot-gogo/QuarkMovieTV/releases/download/v1.0.1/SHA256SUMS.txt) 核对。已安装 1.0.1 扫码版的用户无需重装。此版使用调试签名，未来更换签名时可能需要卸载重装并重新登录。

在极米 Z6X 上，将 `TV101.apk1` 复制到移动硬盘，插入投影仪。在资源管理器的「全部文件」中选中它，选择「其他 → 软件包安装程序」。不同系统版本的菜单和安装限制可能不同。

## 使用方法

1. 在电视或投影仪上打开「夸克影搜 TV 扫码版」。进入「登录 / 设置」，在左侧生成登录二维码，用手机夸克 App 扫码并核对登录信息。右侧二维码用于局域网助手。
2. 选择网盘中的默认转存目录。回到首页后，可以选择豆瓣推荐、搜索片名，或直接输入夸克分享链接。
3. 在预览中检查文件名和大小，勾选需要的视频或字幕，按「一键导入」。完成后可打开已安装的夸克网盘 TV 版或其他指定应用。

## 从源码构建

准备 JDK 17、Android SDK Platform 34 和 Build Tools 34.0.0。设置 `ANDROID_HOME` 或让 Android Studio 创建 `local.properties`。项目自带 Gradle 8.7 Wrapper。

```powershell
# Windows
.\gradlew.bat :app:testReleaseUnitTest :app:assembleRelease
```

```sh
# macOS / Linux
./gradlew :app:testReleaseUnitTest :app:assembleRelease
```

构建产物位于 `app/build/outputs/apk/release/app-release.apk`。包名为 `com.quarkmovietv.app.qrfix`，与旧版独立。当前构建使用本机调试签名，适合本地测试。对外分发前请配置自己的发布签名，妥善保存密钥，不要把密钥提交到仓库。

## 连接与隐私

- **扫码登录**使用夸克网页的登录流程，手机可能显示网页登录。仅确认本人刚发起的请求。登录状态保存在应用本地，可在设置里退出账号。
- **搜索**会把关键词发送给内置搜索站点和启用的自定义 PanSou 搜索源。已有完整分享链接时可以直接输入，跳过关键词搜索。
- **局域网助手**随应用启动，通过 HTTP 端口 8900 接收搜索、分享链接和添加搜索源请求。当前没有配对验证，同一网络上能访问这个端口的设备都能发起操作。仅在可信网络使用，不要将此端口暴露到公网。扫码版已移除手动提交 Cookie 的入口。

## 登录排查与反馈

如果刚生成的二维码就提示过期，先离开设置页，重新进入并生成新码。再用同一部手机扫描自己电脑上[夸克网盘官网](https://pan.quark.cn/)的登录码进行对照，看到确认页即可取消。

6 项单元测试覆盖二维码生成与解码、请求编号、空令牌、等待、过期和确认状态。测试使用虚构数据，第三方服务的变化仍可能影响实际登录。

提交 Issue 时请提供设备型号、系统与应用版本、复现步骤、错误原文，以及提示出现在手机还是电视上。请遮挡二维码、账号、Cookie、提取码和私人链接。

## 许可证

项目源码采用 [MIT 许可证](LICENSE)。Gradle Wrapper 和各第三方依赖保留各自的许可证。项目许可不授予第三方商标、内容或在线服务的使用权。
