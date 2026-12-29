# WeiboBerry 0.1.1

BlackBerry OS 7.1 原生 Java 游客阅读器，目标机型为 Bold 9900。非微博官方产品。首个公开测试版本，尚未完成真机验收。

## 安装与第一次使用

[JAD 入口](https://raw.githubusercontent.com/ZhouYou528/WeiboBerry/ota/v0.1.1/WeiboBerry.jad) · [安装包 ZIP](https://github.com/ZhouYou528/WeiboBerry/releases/download/v0.1.1/WeiboBerry-0.1.1.zip)

旧版浏览器可能无法打开 GitHub HTTPS，或把 JAD 当成文本。遇到这种情况可以使用 ZIP 手动安装。在私人 Wi-Fi 下也可以从源码目录运行 `python3 tools/serve_install.py /路径/WeiboBerry.jad --bind 电脑的局域网IPv4`。用黑莓打开终端打印的临时地址，安装完成后停止服务。临时 HTTP 不加密，请勿在公共网络使用。


解压安装包，将 WeiboBerry-0.1.1 文件夹整个复制到手机。保持 5 个 COD 与 WeiboBerry.jad 同目录，在文件管理器打开 JAD。请先校准手机日期、时间和时区，连接 Wi-Fi。联网和存储卡访问由系统权限控制。

第一次测试建议从首页选择「人民日报」。正文列表出现后按 F 本地关注，打开一条微博按 B 收藏。返回首页按 R 刷新订阅，断网后按 B 确认收藏仍可阅读。应用不会要求微博密码，无需自建服务。

| 位置 | 操作 |
| --- | --- |
| 首页 | S 搜索，R 订阅动态，F 我的关注，B 离线收藏，U 更新 |
| 搜索 | 输入昵称或数字 UID，回车。输入框获得焦点时字母用于输入 |
| 博主主页 | F 关注或取消，R 刷新。触控板中键或触屏打开条目 |
| 正文 | C 读首屏评论，B 收藏或取消，选择配图后下载 |
| 列表 | Back 取消并返回，R 刷新。无访问权限时停止请求 |
| 更新 | U 检查，D 下载，I 确认。检查 ota 分支的更新清单 |

## 联网兼容性

0.1.1 安装包内置 TLS 1.2 和证书指纹。无需电脑、证书文件、系统根证书导入或中转服务器。旧版曾导入的本地指纹不再读取。主机不匹配、证书过期或指纹不匹配时断开连接。请校准系统时间。若仍显示 CERT PIN，请记录报错和发生的页面交给开发者处理，勿安装来源不明的证书。

联网范围限定为访客服务、微博移动站和 wx1–wx4 图片主机。更新使用独立的 GitHub 主机。只支持 ECDHE-RSA 和 AES-GCM。HTTP 302、403 或访客验证提示代表服务访问限制，更新证书无法解除此类限制。

## 数据范围与隐私

搜索词、UID 和微博 ID 通过 HTTPS 发往微博。图片按需请求新浪图床，不携带访客 Cookie。匿名 Cookie 只保存在运行内存中。没有账号登录、发布、私信、后台同步或自动上传。关注、正文收藏和最近订阅动态存于本机 RMS，配图未离线保存。取消关注后会从订阅流隐藏，旧缓存随新内容淘汰。卸载前注意本机数据可能丢失。

关注最多 12 位，收藏 40 条，最近缓存 80 条。订阅刷新逐个获取每位博主的首页，按微博数字 ID 倒序合并去重。单个博主的首页可能超过 160 KB。只读接口返回的文字，长微博可能截断。访客只能看到部分内容，不保证历史翻页、热门评论或持续可用。网页接口无长期兼容保证，公开发行前需确认平台许可。

## 构建及测试

由 bbos7-java 模板生成。JDK 8、BlackBerry Java SDK 7.1、ProGuard 6.2.2 和 Python 3.9+。BB_SDK 目录含 rapc.jar、net_rim_api.jar 和 proguard-base.jar。BILI_JDK 指向 JDK Home。依赖与许可见 NOTICES.txt。assets/sample.der 是经核对的 GitHub 叶证书，供本地解析预热。升级路径预留为 ZhouYou528/WeiboBerry 的 ota 分支，版本目录和清单位于独立分支。

```sh
python3 -B tools/build.py
python3 -B tools/check_package.py build/install/WeiboBerry-0.1.1/WeiboBerry.jad
export JSON_JAR=/path/to/json-20240303.jar
sh tools/test.sh
CP="build/client-0.1.1.jar:$BB_SDK/net_rim_api.jar"
"$BILI_JDK/bin/javac" -cp "$CP" -d build tests/WireCheck.java tests/TrustTest.java tests/Direct.java
"$BILI_JDK/bin/java" -cp "build:$CP" app.mweiboberry.WireCheck
"$BILI_JDK/bin/java" -cp "build:$CP" app.mweiboberry.TrustTest
# 单独的七个主机握手测试，不登录，不提交内容
"$BILI_JDK/bin/java" -cp "build:$CP" app.mweiboberry.Direct
```

测试脚本在临时目录把 org.json.me 导入切换为桌面 org.json。可向 test.sh 传入含 search.json、user.json、feed.json、comments.json 的本地样本目录。安装包使用系统 net_rim_json_org。重复构建请将 BB_OUT 指向新目录。暂存检查区分空挂载 .git 和有 HEAD 的实际仓库。

## 此版验收

- 真实 SDK 编译、CLDC 预验证、RAPC 产物及 5 个同级模块哈希校验通过。
- 本地 0.1.0 读取 0.1.1 清单及 6 个文件、逐个损坏测试通过。
- 桌面匿名联网获得数据，Java 解析测试返回 16 个搜索结果、1 个用户、19 条微博和 8 条评论。包含字段缺失、转义、去重、序列化测试。
- 客户端 JAR 桌面测试通过证书预热、主机隔离、签发者指纹、签名、有效期、拒绝预证书、访客 Cookie 白名单、分块读取、拒绝重定向及超限响应。
- 无实体设备。未验收手机握手、中文输入、真机图片解码、重启持久化和实际 OTA 安装。

## 开发者维护证书

tests/trust 保存 Cert Spotter 公开证书透明度记录和 CA 公开签发链。构建时间核对了 12 条 RSA 签发记录，查询入口为 https://api.certspotter.com/v1/issuances 。签发者来自证书的 CA Issuers 链接、DigiCert、GlobalSign 及 Let's Encrypt 官方证书库。无需在手机访问这些服务。

完整正式叶证书使用 DER 的 SHA-256 指纹。只见预证书的记录不能直接作为正式叶证书。备用路径要求服务器提供与内置签发者 DER 指纹一致的中间证书及已经核对的签发序列号。用 Bouncy Castle 验证正式叶证书 RSA-SHA256 签名、扩展、DNS SAN、用途和有效期。拒绝带 CT poison 标记的证书。GitHub 更新只接受完整叶证书指纹。没有宽泛信任任何 CA 的策略。

开发者用 Python 3、cryptography 及 OpenSSL 运行 python3 tools/issuance.py 复核记录，更新已独立核验的 tests/trust 样本后使用 --write 生成 Defaults.java。预证书的 poison 标记仅在离线核验签发记录时特殊处理。过期记录需要移除或归档，重新验证正式证书并提前发布新包。不可把网络检查代理证书写入包内。当前 GitHub 指纹中较晚的证书到 2027-02-26，访客服务候选记录最晚到 2027-06-27，实际可能提前轮换。这些日期不保证服务可用。更新前需从实际目标网络执行 Direct 和真机回归。
