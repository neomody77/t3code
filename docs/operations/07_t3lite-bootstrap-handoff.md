# t3lite 自举开发交接

更新时间：2026-12-15。目标是先完成可独立使用的核心基础工作台，再由用户在这个工作台内自举开发。服务端已从 Node/Effect 实际切换为 Go，并已原地升级至 `6cecba02`（含 Provider 转向、会话生命周期、终端和搜索修复），实现位于 `apps/server-go`，Tailcat 使用进程内 listener；原 App/Web 的 HTTP/HTTPS/WS 接口继续保留。新鲜真实数据迁移及完整认证/传输链验证已完成，当前状态见下文与 [Go 服务运行说明](../../apps/server-go/README.md)。Windows 自动化/下载站、多 DERP 自动备用等外围仍不恢复。

## Web 直连的前置任务（2026-12-18）

已完成 [Tailcat WASM 与 WebRTC 兼容性验证](08_t3lite-web-direct.md)，选择官方 Tailcat 加本地可重建补丁，首批集成主环境签名附件。旧 Pion 裸 DataChannel 实现仅作对照。不能把 WASM 连接成功、经 DERP/TURN 的传输或浏览器互连演示当作浏览器直连现有 Go 源设备的证明。

## 从这里接续

源码根目录：`/Users/cow/explore/t3code`。本地 host：`http://127.0.0.1:49181`；公开入口：`https://studio.t3lite.shdev.cc`；当前 Go 数据目录：`~/.local/share/t3lite/host-go-5f69fb64`。原 Node 数据目录 `~/.local/share/t3lite/host` 仅保留为历史恢复材料。

前序通过独立临时客户端正常配对、Bearer HTTP 与 WebSocket ticket RPC 创建了项目和空会话，并从 HTTP 快照读回确认（下面的空会话状态是创建当时的历史记录）：

- environment：`f50b758f-0827-4787-9323-d6ae6937eec3`
- project：`2d7c8baa-0972-4f78-9d1d-12927449e67d`，显示名 `t3lite`，根目录为上述源码
- thread：`6cdde9e7-aa10-4775-93c0-71da8ddcaeb0`，标题 `t3lite 自举开发交接`
- 会话链接：`https://studio.t3lite.shdev.cc/f50b758f-0827-4787-9323-d6ae6937eec3/6cdde9e7-aa10-4775-93c0-71da8ddcaeb0`
- 初始状态 `idle`，0 条消息，`activeRunId` / `latestRunId` / `activeProviderThreadId` 均为空。只创建会话，没有启动 agent/provider。用户发送交接指令后才开始接续。

## 当前 Go 运行状态与交接边界

- 当前 Go 完整 SHA-256：`6cecba023e23bbb845264b0ea8d9407a603bada2176e38af231f25294c2bed1d`；永久 release：`~/.local/share/t3lite/releases/6cecba02-clients-993c6c45`。2026-12-15T15:24:58Z 更新任务从 `fca866c8` 切换后记录 `committed`，当时 PID `76094` → `96070`，前后均为 3 个项目、10 个会话。沿用 `host-go-5f69fb64` 和原 Web，未发布新 APK 或 OTA。状态记录：`~/.local/share/t3lite/updates/go-6cecba02/status.json`，停机备份：`~/.local/share/t3lite/backups/go-6cecba02-t3fQF7`。本次检查覆盖本机 HTTP、已认证 WS、内建 Tailcat 启动标记及 Web 哈希，不代表外网链路、真实模型 Steer、手机 UI 或实际 logout/login 已验收。
- DPoP 首次切换问题已修复：精确 public canonical origin 与固定 direct alias 保留；mobile 随机 loopback origin 仅由 Go 内置 Tailcat listener 的私有 context 接受，不凭 forwarded/transport headers 扩权。不能启用旧外部 helper 转发普通 49181 来冒充这个入口。新 base 改变 cookie 名称，浏览器可能需正常重配。
- 切换时的新鲜快照为 `2 projects / 3 threads / 37 messages / 11 runs / 155 turn items`，全 payload、16 个 project 列和 3 个 thread metadata 对照通过；26 个非本次测试源 session 的 binding/method/revoke 保留。这是切换当时快照，后续用户消息和本轮 handoff 自然会增加记录。
- 485 项离线测试及 35 项 live checks 有各自证据；真实 mobile 包通过真实 DERP/Tailcat 验证旧 bound session 读取/renew/ticket/WS101/原 codec RPC，以及 canonical/direct/Tailcat 三路新注册链；7 项负向检查拒绝401。测试 sessions/pairings/临时网关和签名进程已清理。核心通过不代表257方法全实现或视觉全验收；46项视觉检查仍未知/UNVERIFIED。真实 LLM 不在这次验收范围，长 Doze/厂商省电、真实手机最新版、实际 logout/login 仍未验。
- 2026-12-15T15:57Z 单独发布 Steer 启动窗口修复。Go 未重启，目录名仍为 `6cecba02-clients-993c6c45`，但当前 Web index SHA-256 已为 `ab4f8834aaa8f32f0dfcba269779dea7ea6399db5dda4a6440205a938ffc2a65`，直连与公开 HTTPS 均回读一致。不要再按目录后缀推断 Web 版本。上版 Web 与发布记录在 `~/.local/share/t3lite/updates/steer-clients-XtrXaL0e/`。
- Android 生产 OTA `100bb2a5-38f3-8879-82e3-58635ed73c49`，`createdAt: 2026-12-15T15:55:28.000Z`，runtime `10ad6ff453edd2eebd7d07725961e407de8de709`，清单 SHA-256 `8d1b94c4cc61013c498b99ca6ed1440380c43ac5f09537f87ae7896ab544feaf`。114 个资源 HTTPS 回读、三种编码的清单与不匹配 runtime 204 验证通过。未重装 APK 或操作真机，须用户自行在设置 → 关于中检查并重启应用。旧版 `d9bb1d66…` 已备份；已下载新版的客户端需要更新的时间戳才能回退到旧 JS。
- 用户明确“**不用回退。当bug修复就行了**”：后续保持 Go 修问题，不自动回 Node。新私有备份为 `/Users/cow/.local/share/t3lite/backups/20261213T050209Z-go-5f69fb64`；原 Node、旧 `4cb` release/失败 Go base 均只作历史保留，Go 新写入不会回灌 Node。生产权限仍按用户每个具体请求授权，不因交接变成未来无限授权。用户自行操作手机/配对，链接给完整代码块与有效期；交接和分发不得带 code/link、PSK、token、身份私钥或 DB。
- 工作区仍 dirty 且多人并行改动，不 reset/stash/revert 或把所有变更归因本轮，不擅自 commit/push/PR。后续只按用户自举需求修问题，不借冻结产物/源码验收擅自扩展范围。

- 本轮用户明确要求“发送handoff”后，已通过正常 `message.dispatch` / `queue_after_active` 向既有会话发送一次：messageId `a9e59a62-1952-4f96-9f0e-2b789b5bed70`，commandId `3dde44fb-af10-4c5b-bc51-0d0b9b75d1dd`，ack sequence `7`；3822字符正文持久化读回完全一致，仅出现一次。接收 run `run:thread:6cdde9e7-aa10-4775-93c0-71da8ddcaeb0:ordinal:3` 随后失败，未产生助手回复：`unmapped provider event "provider.notification"`，class=`unknown`、code=`null`，使用 `codex` / `gpt-6.1-sol`。已定位为 Go provider→orchestration 事件映射缺口，不能把发送落盘等同于 agent 已成功保留上下文；原5f发送阶段没有重发、重试推理或重启/回退服务。证据见 scratch `work/t3lite-go-cutover/handoff-send/`。

- `328866f3` 已修复 `provider.notification` / `provider.warning` / `provider.child_event` 的非终止事件映射，仍拒绝未知/错误分类的关键控制事件。离线515项race测试/20packages通过；本轮同base停写备份后升级，Go schema及全部records/events/receipts/outbox行逐字节不变（升级前 `2 projects / 3 threads / 38 messages / 12 runs / 157 items`，包含原handoff失败历史）。原绑定DPoP与真实mobile包DERP/Tailcat的读/renew/ticket/WS101原codecRPC、三路新注册链、7负向401和HTTPS/Web资产回归均通过。本次升级备份：`/Users/cow/.local/share/t3lite/backups/20261213-go-upgrade-328866f3`；没有执行任何回Node路径。

- 修复后只发送了一条312字符的简短正常后续turn（不是原run retry，也未重复完整handoff）：messageId `b761de87-1a2a-420f-953f-c013c6c60f26`，commandId `4a98e2c0-5e2d-4829-b7e6-d31e358975b1`，ack sequence `16`，run `run:thread:6cdde9e7-aa10-4775-93c0-71da8ddcaeb0:ordinal:4`。原3822字符handoff仍仅1条且正文不变，ordinal3仍failed。最后正常读取时间 **2026-12-13T06:03:16.709Z**：后续run仍`running`、0条assistant，尚未确认agent接收。仅该native thread既有日志显示 `/responses` 连接失败、`is_timeout=false / is_connect=true`，CLI在同一turn内等待60秒重连；没有额外推理/消息或主动上游请求。相关wrapper/provider设置与原freshNode备份一致，实际home/config及proxy/CA/env names/presence对照未发现可证迁移差异；无DNS/TLS原因结论，不能猜网关故障。管理测试凭据/网关/签名进程及只读订阅已清理，真实Codex run和Go328保留，停止后台观察。证据见 `work/t3lite-go-cutover/upgrade-328866f3/REPORT.md`、`final-status.json` 与 `followup/result.json`。

- 2026-12-13 用户明确“更新”后，已同 base 部署归档修复 `e33ece9e`。新备份 `/Users/cow/.local/share/t3lite/backups/20261213-go-upgrade-e33ece9e` 包含正常关停后的完整 base、两份含 WAL 的一致性 SQLite backup、原启动脚本/plist/隧道指纹。归档 RPC 通过 canonical/direct/真实 mobile Tailcat 的旧绑定及新测试 session 调用，原客户端严格 codec 解码得到 `2 projects / 0 archived threads`；35项认证检查、7项负向401和本地/HTTPS资产及认证边界通过。无 schema 迁移；7条原records中6条逐字节不变，仅目标thread按正常生命周期继续更新；历史events/receipts及全部既有消息原样保留。此次先整体优雅关停而非发送stop，旧ordinal4于 `2026-12-13T10:31:15.728Z` 正常记录为 `interrupted`；用户10:00新增的ordinal5与messageId `d6da8bd8-5f06-4def-af6f-466b4247b648` 保留正文/provider/model，`10:31:16.377Z` 由新服务正常开始，后验只读快照确认已 `completed`，无重复run或重发消息。5个本次测试session撤销、4个pairing inactive，41个其它源session安全状态未改，旧管理token返回401；临时网关/签名进程及订阅清理完毕。未为测试新增归档、消息或LLM turn，未操作手机；Android安装由独立worker负责，不在本后端报告内作成功声明。前条328保留运行的陈述为当时历史，本条更新为当前状态。证据见 `work/t3lite-go-cutover/upgrade-e33ece9e/REPORT.md` 与 `final-status.json`。

- 2026-12-13 用户明确“修改完自动部署，包括手机”后，后端已部署 `fd2f0a85` 并仅对目标thread `6cdde9e7-aa10-4775-93c0-71da8ddcaeb0` 执行官方离线ordinal修复。旧 `3bc38274` 在独立副本因缺retained provenance被拒，从未apply或上线；正式 `fd2f` 通过显式 `--from-node-db` 指向最终5f切换时的 `20261213T050209Z-go-5f69fb64/node-consistent.sqlite`，固定SHA `28d6c7f1b6580ee819d6387ff2ebad2e4d3420c453842955d2fc0428680bedd9`，只读验证原始migration counts与27项导入前缀。真实停写全base+双DB/WAL备份位于 `/Users/cow/.local/share/t3lite/backups/20261213-go-upgrade-3bc38274`（目录名沿用最初候选准备阶段，实际备份及最终产物身份为fd2f）。正式dry-run24、apply24、再次dry-run0，sequence2437→2461；只变24项canonical/visible ordinal，保留精确原body audit1条并新增正常typed修复events24条，消息/run/provider绑定/时间戳、旧events/receipts及其它thread不变。目标仍17messages/51items；两条已有marker的ordinal为2000046/2000047，位于最后两项49/50，HTTP、bounded watermark、WSinitial及旧cursor原reducer重放顺序与fresh snapshot一致。35项DPoP/实际mobileTailcat认证检查（含7负向401）、归档原codec（3projects/0archives）、HTTPS/Web边界均通过。5个本次test session撤销、4个pairing inactive，52个其它源session安全状态未改，模拟器App诊断session保留。没有新消息/LLM测试、手写SQL修复、Node迁移或第二次重启；手机安装/模拟器呈现由独立owner验证，不以DB或API成功代替App验收。最终证据见 `work/t3lite-go-cutover/upgrade-fd2f0a85/REPORT.md`、`final-status.json`。

- 同轮独立source/emulator owner已验证正式APK `32e0866e…` 在原App/旧cache上自然恢复：首次观察ready为 `2026-12-13T11:55:29.037Z`，没有手动retry、导航、restart、重配或清缓存；原6:48回复后，7:01用户marker及助手marker顺序正确。正常返回Chats列表再进入同会话，`11:56:16.534Z`仍同序且无Syncing/Failed。未新发消息或LLM，App测试身份保留；证据为 `work/t3lite-existing-thread-visibility-fix/final/live-validation.json`、`timeline-natural-recovery.png`、`timeline-reentered.png`。这是功能后验，不宣称46项完整视觉验收。真实手机正式32e覆盖安装与全APK回读由独立installer完成，见 `work/t3lite-about-phone-update/REPORT.md`；真实手机没有打开App验证运行时OTA选择或页面。

- 2026-12-13 自动部署有界shell恢复修复 `9fe72653`：仅更换Go，未再修ordinal或修改旧audit；244项Go/Tailcat输入前后同SHA `7d906eb29e03e1a2409ffb8180764d69ca553fec7d4d0d903f6ff8ed1dda90ae`，modules/Web/notices与fd2f一致。新0700/0600停写完整base与双SQLite/WAL一致备份为 `/Users/cow/.local/share/t3lite/backups/20261213-go-upgrade-9fe72653`。原已知cursor2461历史shell重放曾25秒/385ACK仍无synchronized；新实现只查至多65个sequence key，64预算外走现有snapshot-required/HTTP正常刷新，thread订阅不裁剪。上线单轮本地原codec smoke：旧cursor2461 HTTP返freshshell、WS capability返snapshot-required；fresh HTTP cursor可resumable、WSfresh与freshcursor收到synchronized。3projects/5threads，目标29messages/87items、所有ordinal严格增序、旧marker2000046/2000047及49/50位置保留，boundedmax2000083。无schema变化，全部消息/run/item/audit/旧events/receipt保留；并发正常App进入会话仅更新visited timestamps并新增相应visit events/receipts。35项认证（含7负向401）、真实mobileTailcat/原codec归档、local+HTTPS边界通过；仅本次5test session撤销/4pair inactive，其它58source sessions安全字段原样。后端没有新message/LLM、手机安装或设备操作。源码owner独立进行公网3轮和模拟器4cold/6warm后验；基线AX实际观察label是 `Reconnecting 2 environments`，2–4s只是一般连接提示消失观测上界，不能当独立shell同步耗时，也未证用户手机当前cursor/特定SyncingUI。证据见 `work/t3lite-go-cutover/upgrade-9fe72653/REPORT.md`、`final-status.json`。

- 2026-12-14 部署 Go `d3f2a362` 与纯 JS OTA `0376fe02-7cf5-8870-86ab-c44dc6c0e2e8`（`createdAt: 2026-12-13T16:24:09.000Z`，native runtime `10ad6ff453edd2eebd7d07725961e407de8de709`），修复长会话消息打开与重入延迟：Go 补齐 `ProjectThreadProjectionForWire` / `ProjectTurnItemForDetail`、`DedupeSnapshotBodies`、`OmitLocalVisibleTurnItems`、`EncodeRecordIdTable`、有界 `/bounded`（最新 10 个用户 turn / 1 MiB 上限）、`/history` 分页、WS `subscribeThread` 128 事件 / 1 MiB  coalesced 有界恢复与批帧发送，并停止 `thread.visit` / `thread.mark-unread` / `thread.tag.set` 递增 `updatedAt`；客户端补齐 `[t3lite.sync]` `thread`/`thread_view` 观测与 `ThreadFeed` 落地 ref/定时器清理。备份 `/Users/cow/.local/share/t3lite/backups/20261213-go-upgrade-d3f2a362`（双 SQLite integrity `ok`）。公网 `6cdde9e7` `/bounded` 由 `1,574,586 B` 降至 `133,707 B`（`hasMoreHistory=true`），`/history` 返回 `47,086 B` 38 条且严格 `@t3tools/contracts` 与 `mergeOlderHistoryIntoProjection` 验证通过；模拟器 `emulator-5554` 验证 OTA 冷启保留、长会话首次/冷重入落地均在 `466.8–673.2 ms`（解码 `1.1–15.9 ms`、列表落地 `< 2 ms`）且 **Load earlier activity** 在 `147.4 ms` 内拉取并渲染 38 条更早记录。真实手机 `10.128.1.253:36343` 未触碰，用户可按需在 About 手动拉取 `0376fe02`。详情见 `work/t3lite-message-load-latency/REPORT.md`。

- 2026-12-14（UTC `2026-12-13T21:30–21:32`）部署发布版 `391a9a27-clients-1e3f77ca`（Go PID `56319`）与更新的 Android 纯 JS OTA `379f8c80-f229-87ed-8d6c-299ca92caaac`（`createdAt: 2026-12-13T21:30:19.000Z`，native runtime `10ad6ff453edd2eebd7d07725961e407de8de709`）：彻底删除 `client-runtime` / `mobile` 中所有 `[t3lite.sync]` / `syncDiagnostics` 客户端遥测；并在 Go、`client-runtime`、Web 与 Mobile 全链路清除 Antigravity 提供商入口、拦截并过滤 `agy-cli/*` 与 `antigravity/*`（含 `antigravity-default`）模型配置，同时完整保留历史会话与用量记录。停写备份位于 `/Users/cow/.local/share/t3lite/backups/20261214-go-upgrade-391a9a27`，并已从 `host-go-5f69fb64`、`host-go-4cb0288e`、`host` 三处既有目录的 `userdata/settings.json` 与 `caches/claudeAgent.json` 清理遗留的 `agy-cli/*` 自定义模型、`agy-cli/gemini-4-neon` 收藏及缓存模型（保留其他模型、SQLite 数据与配对状态）。上线后验证（`work/t3lite-agy-removal-deploy/live-verification.json`）确认 `https://studio.t3lite.shdev.cc` 与 `http://127.0.0.1:49181` 均返回 `3 projects / 7 threads`、无 `antigravity` driver 或 `agy-cli` 模型、三条负向 `server.updateSettings` 写入均被拒绝并保持 `settings.json` 未修改，临时测试 session 撤销后返回 `401`。公网 HTTPS OTA 校验（`work/t3lite-agy-removal-deploy/ota/public-verification.json`）确认新 manifest（SHA `d7ecce78ee12019a496285ac31e56f00a25b059781794c9f2f94312a55bb115f`）与 Hermes launch bundle（SHA `77a3a33f05f397c08573a5d033592df820b1c09019a5147d34174e2e92107692`，`31,951,082 B`）不含 `[t3lite.sync]` 且包含 `agy-cli` 过滤护栏。真实手机 `10.128.1.253:36343` 未触碰，用户可在 App 内通过 **Settings → About → Check for updates** 拉取最新 OTA。

- 2026-12-14 部署 Go 协议审查修复版 `6cdeac18-clients-1e3f77ca`（Go SHA `6cdeac1871a049a8e8cd90606004abc3ff2da3db1300e91f6101d31b0e72d99c`，PID `75909`；Web `1e3f77ca` 与 Android OTA `379f8c80-f229-87ed-8d6c-299ca92caaac` 保持不变）：
  1. `subscribeThread` 带 `afterSequence` 时在事务内检查 `thread` 存在性与 `deletedAt`，不存在或已于游标前删除的线程回落 snapshot 报错 `thread_not_found`，不再误发 `synchronized`；若在游标之后删除，则正常重放 `thread.deleted` 与 `synchronized`。
  2. `/history?view=work` 展开延迟工作组时排除 `persistentOutput`（保留内联的 `send_to_user` / `htmlRender` 等不再重复返回）。
  3. `/history?view=conversation` 首轮选页不再提前按非对话工作项计字节（避免被大段工作项截断返回空页）；非法 `view` 参数定义 `ErrInvalidHistoryView` 并由 `httpThread` 映射为 HTTP `400`（`reason: "invalid_command"`）。
  4. `subscribeThreadStream` 实时尾随循环接入 `CoalesceThreadReplayEvents` 与 `1 MiB` 字节预算分批发送（`sendCoalescedBatches`），防止长包阻塞或单帧膨胀。
  全量 `go vet ./...` 与 `go test -race ./... -count=1` 20 个包（含新增单测与 `thread-bounded-oracle.mjs`）全部通过；停写备份位于 `/Users/cow/.local/share/t3lite/backups/20261214-go-upgrade-6cdeac18`（双 SQLite `integrity_check=ok`）。线上验证（`work/t3lite-go-review-fixes/live-verification.json`）确认公网与本地 `3 projects / 7 threads`、3 项 `agy` 负向拦截、`view=bogus -> 400 invalid_command`、不存在线程 `afterSequence=1 -> Exit Failure` 与测试 session 撤销 `401`；真机 `10.128.1.253:36343` 未触碰。

- 2026-12-14 部署统一 Go ACP 层与官方 Antigravity 支持版 `fca866c8-clients-993c6c45`（Go SHA `fca866c86c24e88a555b771e73aa547b83186f2c57e3167586704afebefb35a8`，Web `993c6c454dd6916ab09396fec462f9c4902c95a921b8ae057113d8f8bb876b1e`，PID `76094`）与更新的 Android 纯 JS OTA `d9bb1d66-8829-8c4c-87a2-6eb4b280ed29`（`createdAt: 2026-12-13T22:38:31.000Z`，native runtime `10ad6ff453edd2eebd7d07725961e407de8de709`）：
  1. 服务端新增通用 stdio JSON-RPC 2.0 ACP 客户端 `apps/server-go/internal/provider/acp.go` 与薄驱动 `antigravity.go`，仅调用 Google 官方未修改 `antigravity-cli`（`antigravity acp --gemini-dir <profile> --app-data-dir antigravity-acp`），支持 SHA-512 校验安装、Google `--login` OAuth 与 Gemini API Key 两种官方认证、ACP 模型探测与 `models-cache.json` 缓存、8 KiB 有界工具输出与在 Go 侧按 runtimeMode 执行 `session/request_permission` 授权映射。
  2. `provider` / `config/settings` / `host` / `client-runtime` / `web` / `mobile` 恢复官方 `driver === "antigravity"` 原生支持，同时将禁用护栏精确维持在非官方 `agy-cli`、`agy-cli/*` 与 `antigravity/*`；默认注入未启用 `antigravity` 槽位（`setup: {canAuthenticate: true, canInstall: true}`），`server.refreshProviders` 对已认证实例触发 ACP 模型刷新。
  3. 离线验证：`go vet ./...` 与 `go test -race ./...` 全量 20 个 Go 包（含新增 `acp_test.go`）通过；`@t3tools/client-runtime` `typecheck` 与 191 文件 / 2,478 tests 通过；`@t3tools/web` 5 文件 / 188 unit tests 与 `vp build` 通过（`apps/web/dist/` 无 `[t3lite.sync]`）；`@t3tools/mobile` `typecheck` 与 6 文件 / 104 tests 通过；隔离官方 `antigravity-cli 1.5.30` 下载、SHA-512 校验、`--version`（95.46 ms）与真实 ACP `initialize`（56.72 ms）冒烟通过。
  4. 确认活跃 run 与待发 outbox 为 0 后停机备份至 `/Users/cow/.local/share/t3lite/backups/20261214-go-upgrade-fca866c8`（`go-state.sqlite` 与 `statev2.sqlite` 双 `integrity_check=ok`）。线上验证（`work/t3lite-acp-antigravity/live-verification.json`）确认 `https://studio.t3lite.shdev.cc` 与 `http://127.0.0.1:49181` 均为 `3 projects / 8 threads`、`antigravity` 默认未启用槽位、`agy-cli/*` 与 `antigravity/*` 负向写入拒收、`settings.json` 不变、测试 session 撤销后 `401`；公网 `https://t3lite.shdev.cc/updates/manifest` 已生效新 OTA `d9bb1d66-8829-8c4c-87a2-6eb4b280ed29`（launch bundle HTTP 200）。真机 `10.128.1.253:36343` 与 `/Users/cow/Services/t3code/` 均未触碰。

## 已完成状态

- 保留配对、多电脑、多用户 guest 分享；默认 full-access。裁剪官方账号、遥测、GitHub/MCP/设备/workflow 等外围。
- Tailcat 适配与 HTTPS 并存；同 environment 最多 2 条 warm route、最多 1 条 Tailcat；备用 route promotion 重新取票据。
- Android FGS 默认关闭；同一 ReactRuntime 支持后台 headless 与通知 Stop；App 错误文本通过 ErrorText 支持长按复制。
- 当前production APK已于2026-12-13由独立installer通过Wi-Fi `adb install -r` 覆盖到SM-S9360/Android17：包名 `cc.shdev.t3lite`，版本 `2.3.0` / code `1`，UID10406前后不变，保留应用数据。返回Success后pull实际base.apk，完整SHA、Hermes bundle、签名、runtime、manifest与candidate逐项匹配。未打开或操作真实手机App；证据见 `work/t3lite-about-phone-update/REPORT.md`。
- 当前APK：`/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-existing-thread-visibility-fix/final/t3lite-about-timeline-production.apk`；完整SHA-256 `32e0866e7e50e95922213c7db195a859d83e26a11c677bde2dd08f74eb590d00`（207,713,946B），runtime `434991f5d4d14f9f34efd7127d93339471de8013`，embedded manifest ID `cffa16dc-3f65-4556-95ad-3447e6b0f061`。手机未启动，实际运行时选择的缓存OTA/updateId仍未观测。历史bootstrap包 `deliverables/t3lite-android/t3lite-2.3.0-production-bootstrap-8b155741.apk`、SHA `8b1557413546576f3e3209af51db85501e01c8fe439cef10bba74912f103ebeb`保留，不能当作当前安装包。
- 历史 `8b155741…` 修复版曾在独立 API35 模拟器实际启动、Tailcat 连接 sandbox、打开会话并读取 fixture 文件。匹配本地 OTA 目录为同级 `ota-bootstrap-8b155741`，update ID `b04437f1-d507-85f0-bbf9-4a2614def961`；未上传。前一版 `production-unified-351454eb.apk` 仅作历史产物保留；这些记录不代表当前32e的运行时OTA选择。
- Selfhost DERP 已配置 currenthost region 901 / `derp.shdev.cc`，STUN 3478；独立客户端 handshake 和 HTTP 通过，观测 path 为 direct。这没有证明实际使用了 DERP relay。公共 DERP 仅备份，没有自动 fallback。
- 固定 HTTPS 通过 gateway Caddy + SSH Unix socket 转发本机。登录自启已配置：`~/Library/LaunchAgents/cc.shdev.t3lite.local.plist` 和 `cc.shdev.t3lite.studio-tunnel.plist`，0600、plutil 校验通过、RunAtLoad + KeepAlive；继续使用 `~/.local/share/t3lite/` 下原启动脚本。配置安装时未重启当前 host/tunnel。

## 仍需真实验收

Android 隔离验收本轮已完成（下文“未取得 Android worker 最终结果”是前序检查快照）：独立 Release preview shell + 本地 OTA 实际验证 sandbox 配对/Connected、fixture 会话发送/停止/脚本回复、PTY 输入输出及文件写入/读取、显示错误长按复制全文、通知拒绝/允许与 Stop、健康 FGS 前后台和约 67 秒屏幕关闭保持同一 native proxy。修复路由失败反馈循环及离线恢复退避后，两次从 Connected 断网到明确 offline，再恢复 Connected，且每次读取此前未打开的新 fixture 文件，均通过；没有重新配对或重启 App。

真实 OTA 下载/显式重启应用、About 可见 JS 标记、deep link、同 manifest 不重复下载、无匹配 runtime 的 native 204、离线冷启动缓存更新均通过。发现并修复 OTA public config 遗漏 scheme 的启动失败；失败 update 被 SDK 记录 failed，第二次冷启动实际回退嵌入包，原配对/会话保留。测试只使用本地脚本 provider，没有真实模型请求。最终 production APK 的同 sandbox 连接/文件读取另行通过；不等于真实手机、长时 Doze/厂商省电、真实 provider 推理、附件上传或完整视觉验收。证据与局限见 `work/t3lite-v1-closure/android/ANDROID-RESULT.md`。

2026-12-13 核心接口复验已通过：独立临时 bearer session 经 HTTP 读回上述项目与会话，经 WebSocket RPC 确认 Codex / Claude 为 `ready`、`authenticated`，读取本交接文档，并在项目内临时目录完成中文内容写入读回。独立 PTY 在源码目录执行 `pwd` 与 `codex --version`，返回正确路径与 `codex-cli 0.177.3`。测试终端、文件已清理；临时 session 已撤销，原 token 请求返回 401。证据为 scratch 下 `work/t3lite-core-acceptance/result.json`，复验脚本为同目录 `check.mjs`（运行时签发临时凭据，不保存 token）。这只证明接口与 PTY 可用，没有启动 provider 推理，也不代表 UI 验收通过。

当前 Go host 与 tunnel 的 launchctl 状态已验证 running；Go 切换确实替换了原 Node host，隧道配置未改。前序 `task00509fc5` 的结果已在下列 Android 报告中，不因历史待验证快照而重复执行。

- 下次真实 logout/login 后，host 与 tunnel 自动恢复尚未验证。
- 真实手机是否显示 Connected 尚未获得用户确认。真实手机由用户操作，禁止擅自操作 UI、截图、输入或冷启动；提供配对链接时用完整的新链接代码块，让用户自己打开，不消费用户手机配对码。
- 隔离 Android worker `task00509fc5` 的本轮结果已写入 `work/t3lite-v1-closure/android/ANDROID-RESULT.md`，模拟器核心连接/后台与最小 OTA 闭环已实测；不要因前序快照中的待验证状态重复执行。
- 旧 OTA publish 已过时；本轮匹配修复 APK 的 `deliverables/t3lite-android/ota-bootstrap-8b155741` 仅本地生成，未上传。旧 Windows ZIP 尚未刷新最新 runtime，不可当作当前交付。
- 现有构建、接口快照和连接测试不代表完整视觉/UI 验收通过。

## 操作约束

- 保留当前数百项 dirty 工作区及其他并行改动；没有 commit/push/PR。原3822字handoff消息仅发送一次并保留failed历史。修复部署后按用户handoff目标的补充授权，只允许另发一条简短正常后续turn，请 agent 读取原handoff/文档并确认接收；它不是原run重试，不重复完整正文、不更换provider/model、不直接写数据库。
- 仓库 TS/运维脚本使用 Node 26：`/Users/cow/.local/share/fnm/node-versions/v26.13.1/installation/bin/node`；当前常驻 host 为上述 Go binary。Python 使用 `uv` / `uvx`，不使用系统 pip。
- 源码、APK/ZIP、日志和交接文档禁止带 token、capability、cookie、PSK、私钥或一次性配对码。本次临时 API session 已通过本地管理 CLI 撤销，使用原 token 请求返回 401；pairing/auth 和临时 session-list 文件已移除，剩余 scratch 文件均为 0600。不复用手机 credentials。
- 生产访问每个请求都需要明确授权。此次授权只涵盖本地 t3lite host 管理 API；不延伸到其他 gateway、ERP、DERP 或生产数据。需生产数据/配置时请用户粘贴，除非用户明确授权访问对应环境。
- 不改 harness settings，不创建其他 T3 Code 宿主 thread，不开启已取消任务。先读现有实现和已有验证报告，按真实剩余问题推进。

## 证据入口（均在源码外）

scratch 根：`/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a`。

- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-acp-antigravity/`：Go 通用 ACP 抽象与官方 Antigravity 支持上线版 `fca866c8-clients-993c6c45` 验证证据（`smoke-result.json`、`live-verification.json`、`verify-live.mjs`、`ota/local-verification.json`、`ota/live-manifest.json`）。
- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-go-review-fixes/`：Go 协议审查 4 项修复发布版 `6cdeac18-clients-1e3f77ca` 线上验证证据（`live-verification.json`、`verify-live.mjs`）。
- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-agy-removal-deploy/`：去除 `[t3lite.sync]` 遥测与 Antigravity / `agy-cli` 模型清理后的 Go+Web 上线验证（`live-verification.json`）及 Android 纯 JS OTA `379f8c80-f229-87ed-8d6c-299ca92caaac` 本地与公网 HTTPS 验收证据（`ota/local-verification.json`、`ota/remote-publish-result.json`、`ota/public-verification.json`）。
- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-message-load-latency/REPORT.md`：有界线程快照、历史分页、Go `d3f2a362` 升级、`0376fe02` OTA 发布与模拟器前/后实测对照报告。
- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-go-cutover/upgrade-328866f3/REPORT.md` 与同目录 `final-status.json`：当前Go原地修复升级、数据/认证/真实Tailcat回归及后续接收turn记录。
- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-go-rewrite/provider-extension-fix/REPORT.md`：通知事件映射修复、515项离线测试和328冻结产物证据。
- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-go-cutover/attempt2-5f69fb64/REPORT.md` 与同目录 `final-status.json`：前序5f真实Go切换、数据保留、认证/真实Tailcat传输与清理记录，版本已被328升级取代。
- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-go-rewrite/multi-transport-dpop/REPORT.md`：DPoP 多入口修复、冻结产物和485项离线测试证据。
- `/Users/cow/Services/t3code/state/scratch/2026-11-16-n100-magpie-84305b2a/work/t3lite-go-core-acceptance.md`：核心功能、Web/Android preview验收及未验证边界。
- `work/t3lite-bootstrap-session/result.json`：前序项目/会话真实 ID、RPC sequence、初始空闲状态；`thread-verified.json` / `shell-verified.json`：认证 HTTP 读回结果。
- `work/t3lite-unified-release/RELEASE-REPORT.md`：前序统一发布交付记录。
- `work/t3lite-v1-closure/android/ANDROID-RESULT.md`：本轮实际 Android 核心闭环、连接恢复/OTA 修复、最终 production APK 与匹配本地 OTA 产物。
- `work/t3lite-background-connection/IMPLEMENTATION-REPORT.md`：后台连接实现记录。
- `work/t3lite-transport-adapter/result.md`：transport 适配说明。
- `work/tailcat-integration/STATUS.md` / `VALIDATION.md`：Tailcat 实现与验证。
- `work/t3lite-copyable-errors/coverage.md`：错误文本复制覆盖情况。
- `work/t3lite-studio-domain/deployment-summary.md` / `deployment-report.md`：studio 域名部署证据；登录自启状态以本文及最新实际验证为准。

本次范围为认证管理 API 操作与交接文档，没有 UI 布局变动；UI detail review 适用性：NOT_APPLICABLE。尚未进行页面视觉验收。
