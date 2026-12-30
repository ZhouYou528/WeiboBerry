# WeiboBerry 1.0.0

面向 BlackBerry OS 7.1 的非官方微博游客阅读器，按 Bold 9900 的屏幕和全键盘设计。设备直连，内置 TLS 1.2 和证书指纹。无需注册、搭建中转服务或导入证书。

[直接安装 JAD](https://raw.githubusercontent.com/ZhouYou528/WeiboBerry/ota/v1.0.0/WeiboBerry.jad) · [完整安装目录](https://github.com/ZhouYou528/WeiboBerry/tree/ota/v1.0.0) · [真机测试清单](docs/device-test.md) · [更新记录](CHANGELOG.md)

<img src="docs/day.png" width="48%" alt="日间首页示意"> <img src="docs/night.png" width="48%" alt="夜间首页示意">

上图为桌面模拟渲染，内容为示例。真机安装和显示效果待验证。

## 安装与第一次使用

已有 0.2.1 时，在首页按 U 进入更新页，检查到 1.0.0 后按 D 下载，按 I 确认。请保留旧版直接覆盖，避免丢失本机数据。首次安装可用手机浏览器打开 JAD。若浏览器无法连接 GitHub，可用 BerryDock 选择含 JAD 与全部 6 个 COD 的同一目录安装。

先校准手机日期、时间和时区，连接 Wi-Fi。首页按 D 进入广场，从热搜或热门微博找到感兴趣的博主，在主页按 F 本地关注。回首页按 R 刷新。按 M 进入「我的」，可按分组阅读或断网查看已缓存的文字。

关注和收藏仅保存在手机上。扫码登录、同步账号关注、点赞和发布尚未开放，详见[授权调研](docs/authorization.md)。游客访问可能遇到登录提示，尤其是翻页时。应用会保留已读到的列表。

| 位置 | 操作 |
| --- | --- |
| 首页 | D 广场，S 搜索，M 我的，O 设置，F 关注列表，B 收藏，U 更新，T 回顶部并标记已读，R 刷新 |
| 广场 | 选择热搜进入话题，H 看热门微博 |
| 搜索 | 输入关键词回车，纯数字按 UID 打开。查昵称请选择「搜索博主」。支持本地搜索，可清除最近 10 条记录 |
| 博主主页 | F 关注或取消，G 设置本地分组 |
| 翻页 | N 在首页展开更多缓存，在博主、话题、热门和搜索结果尝试加载下一页 |
| 正文 | C 评论，H 热门回复，L 尝试全文，B 收藏或取消，P 看图，Y 复制链接 |
| 评论 | N 下一页，P 上一页。热门评论另列，最多展示每条返回的前三条子回复 |
| 图片 | P 上张，N 下张，Z 或中键缩放，放大后用触控板平移，S 保存，R 重试 |
| 列表 | Back 取消并返回，R 刷新。无访问权限时停止请求 |
| 更新 | U 检查，D 下载，I 确认。检查 ota 分支的更新清单 |

## 经典阅读界面

首页的未读数按本机最近动态中比上次标记更新的微博计算。首次建立基线时不计已有微博。首页按 T 或点标题栏可回到顶部并标记已读。设置支持关闭启动自动刷新、三档行距、三档字号、三档看图质量、夜间模式和省流量模式。省流量模式隐藏列表头像和缩略图，暂停自动展开全文，仍可手动看图和展开。

博主资料取自公开结果。长微博尝试读取同一微博 ID 的公开详情，最多读取 12000 个正文字符，失败保留预览。正文下方最多列出 12 个话题和提及入口，话题打开公开结果，提及按昵称搜索。接口受限时可能缺少资料、全文或子回复。看图质量按所选档位请求，清晰图受图床和 480 KiB 下载上限影响，保存的是实际下载的版本。

适合屏幕、帧数不超过 60 且系统可解码的小 GIF 可在原始视图播放。较大动图可能只显示静态图或超过下载上限。移动焦点时仅从本机缓存预读相邻图片。

## 关注时间线

首页读取本机关注和最近微博，再逐个刷新博主。没有微博账号同步。每条预览最多四行正文和九张缩略图，转发内容使用独立引用框。首页复用未变化的微博行。头像和缩略图在内存中最多保留 32 张。本地读取和网络下载分开排队，图片完成后只重绘相关行。图片请求失败时保留文字，按 R 刷新可重试。

点击博主时先显示昵称和关注按钮。优先显示缓存，没有内容时显示占位和加载进度。内存保留最近五位博主的数据，90 秒内再次打开可直接阅读。需要立即联网时按 R。应用分别短暂复用微博接口和同一图床主机的连接，实际速度取决于网络和服务端。

## 联网兼容性

1.0.0 安装包内置 TLS 1.2 和证书指纹。无需电脑、证书文件、系统根证书导入或中转服务器。旧版曾导入的本地指纹不再读取。主机不匹配、证书过期或指纹不匹配时断开连接。请校准系统时间。若仍显示 CERT PIN，请记录报错和发生的页面交给开发者处理，勿安装来源不明的证书。

联网范围限定为访客服务、微博移动站和 wx1–wx4、tvax1–tvax4、tva1–tva4 图片主机。更新使用独立的 GitHub 主机。微博支持 ECDHE-RSA 和 ECDHE-ECDSA，均使用 AES-GCM。HTTP 302、403 或访客验证提示代表服务访问限制，更新证书无法解除此类限制。

## 数据范围与隐私

搜索词、UID 和微博 ID 通过 HTTPS 发往微博。列表显示时自动请求新浪图床的头像和缩略图，点击后请求大图，不携带访客 Cookie。匿名 Cookie 只保存在运行内存中。没有账号登录、发布、私信、后台同步或自动上传。关注、正文收藏和最近订阅动态存于本机 RMS，头像和缩略图另存于独立 RMS，最多 64 张，每张最多 12 KiB，读取时忽略超过 7 天的图片。过期数据可留在槽位中，后续写入会替换。图片缓存键不含查询参数。大图仅在主动保存时写入存储卡根目录或手机图片目录。取消关注后会从订阅流隐藏，旧缓存随新内容淘汰。卸载前注意本机数据可能丢失。

关注最多 12 位，收藏 40 条，最近缓存 80 条。订阅刷新逐个获取每位博主的首页，按微博数字 ID 倒序合并去重。单个博主的首页可能超过 160 KB。只读接口返回的文字，长微博可能截断。访客只能看到部分内容，不保证历史翻页、热门评论或持续可用。网页接口无长期兼容保证，公开发行前需确认平台许可。

## 构建及测试

由 bbos7-java 模板生成。JDK 8、BlackBerry Java SDK 7.1、ProGuard 6.2.2 和 Python 3.9+。BB_SDK 目录含 rapc.jar、net_rim_api.jar 和 proguard-base.jar。BILI_JDK 指向 JDK Home。依赖与许可见 NOTICES.txt。assets/sample.der 是经核对的 GitHub 叶证书，供本地解析预热。升级路径为 ZhouYou528/WeiboBerry 的 ota 分支，版本目录和清单位于独立分支。

```sh
python3 -B tools/build.py
python3 -B tools/check_package.py build/install/WeiboBerry-1.0.0/WeiboBerry.jad
export JSON_JAR=/path/to/json-20240303.jar
sh tools/test.sh
CP="build/client-1.0.0.jar:$BB_SDK/net_rim_api.jar"
"$BILI_JDK/bin/javac" -cp "$CP" -d build tests/WireCheck.java tests/TrustTest.java tests/Direct.java
"$BILI_JDK/bin/java" -cp "build:$CP" app.mweiboberry.WireCheck
"$BILI_JDK/bin/java" -cp "build:$CP" app.mweiboberry.TrustTest
# 单独的七个主机握手测试，不登录，不提交内容
"$BILI_JDK/bin/java" -cp "build:$CP" app.mweiboberry.Direct
```

测试脚本在临时目录把 org.json.me 导入切换为桌面 org.json。可向 test.sh 传入含 search.json、user.json、feed.json、comments.json 的本地样本目录。安装包使用系统 net_rim_json_org。重复构建请将 BB_OUT 指向新目录。暂存检查区分空挂载 .git 和有 HEAD 的实际仓库。

## 1.0.0 验证范围

- SDK 7.1 编译及预验证通过。线上 JAD 与 6 个 COD 共 470060 字节，均已回下载核对。0.1.1 至 0.2.1 的已发布更新器通过清单读取和文件损坏检测。
- 桌面验证覆盖公开数据解析、旧存储格式、缓存失效、离线队列和本地 TLS 握手。运行 `python3 tests/loopback.py` 可复测 RSA、ECDSA 和不受信证书拒绝。
- 云端 Java 直连 GitHub 的 TCP 连接被拒绝。线上文件验证使用 HTTPS 下载后交给旧版更新器，仍需真机验证网络与安装。

## 开发者维护证书

tests/trust 保存 Cert Spotter 公开证书透明度记录和 CA 公开签发链。构建时间核对了 16 条 RSA 或 EC 签发记录，查询入口为 https://api.certspotter.com/v1/issuances 。签发者来自证书的 CA Issuers 链接、DigiCert、GlobalSign 及 Let's Encrypt 官方证书库。无需在手机访问这些服务。

完整正式叶证书使用 DER 的 SHA-256 指纹。只见预证书的记录不能直接作为正式叶证书。备用路径要求与内置签发者 DER 指纹一致的中间证书（可从安装包加载）及已经核对的签发序列号。用 Bouncy Castle 验证正式叶证书 RSA-SHA256 签名、扩展、DNS SAN、用途和有效期。拒绝带 CT poison 标记的证书。GitHub 更新只接受完整叶证书指纹。没有宽泛信任任何 CA 的策略。

开发者用 Python 3、cryptography 及 OpenSSL 运行 python3 tools/issuance.py 复核记录，更新已独立核验的 tests/trust 样本后使用 --write 生成 Defaults.java。预证书的 poison 标记仅在离线核验签发记录时特殊处理。过期记录需要移除或归档，重新验证正式证书并提前发布新包。不可把网络检查代理证书写入包内。当前 GitHub 指纹中较晚的证书到 2027-02-26，访客服务候选记录最晚到 2027-06-27，实际可能提前轮换。这些日期不保证服务可用。更新前需从实际目标网络执行 Direct 和真机回归。
