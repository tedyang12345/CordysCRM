# 教育行业定制版说明（CordysCRM）

本分支在官方 CordysCRM 基础上做教育行业（中高职、职业本科、普通本科院校）项目型销售定制，登录页与版权信息保持官方原样，重点调整客户/联系人/商机/线索/跟进记录字段、商机阶段、地区范围，并移除企业版仪表盘入口。

- 仓库：https://github.com/tedyang12345/CordysCRM
- 镜像：`ghcr.io/tedyang12345/cordyscrm:education`
- 运行实例：`http://192.168.10.190:8081`

## 一、字段与流程定制内容

### 1. 客户（院校）
- 内置字段调整：
  - 客户名称 → **院校名称**
  - 客户等级：A-高意向 / B-中意向 / C-低意向
  - 客户类型：院校 / 合作企业 / 渠道伙伴 / 其他
  - 客户来源：大赛报名 / 转介绍 / 官网咨询 / 展会 / 主动开发 / 社交媒体 / 广告投放 / 其他
  - 线上来源详情：官网 / 公众号 / 小程序 / 其他
  - 地区：仅显示中国省份和直辖市，不显示国外国家/地区
  - 已移除内置字段：客户行业
- 新增扩展字段：
  - 院校层次：中职 / 高职专科 / 职业本科 / 普通本科 / 技工院校 / 其他
  - 办学性质：公办 / 民办 / 其他
  - 院系/二级学院
  - 专业群/重点专业
  - 在校生规模(人)
  - 客户阶段：新线索 / 已联系 / 需求沟通 / 方案报价 / 立项招标 / 已成交 / 已流失 / 暂缓
  - 合作方向（多选）：实训室建设 / 课程资源建设 / 师资培训 / 产教融合 / 产业学院 / 其他

### 2. 联系人（教师/院领导）
- 新增扩展字段：职务/职称、院系/部门、角色（决策人/使用人/影响者/引荐人/其他）、备注。
- 已移除扩展字段：微信。

### 3. 商机（项目机会）
- 内置字段调整：商机名称→**项目名称**、商机来源→**项目来源**、金额→**项目预算(元)**、意向产品→**意向产品/方案**、结束时间→**预计成交日期**、可能性→**赢单概率**、备注信息→**项目备注**。
- 地区：仅显示中国省份和直辖市。
- 新增扩展字段：
  - 项目类型：实训室建设 / 课程资源建设 / 师资培训 / 产教融合 / 产业学院 / 其他
  - 资金来源：财政专项 / 双高经费 / 学校自筹 / 专项债 / 企业投入 / 其他
  - 采购方式：公开招标 / 竞争性磋商 / 竞争性谈判 / 单一来源 / 询价 / 校内采购 / 待定
  - 专业群/专业方向、建设内容/需求概述、预计实施时间、竞争对手、关键决策人

### 4. 线索
- 院校名称、联系人姓名、客户需求/项目需求、线索进度（新线索→已联系→需求确认→方案报价→立项招标→赢单/输单）、线索来源与客户来源一致。
- 新增：意向项目类型、联系人职务。
- 地区字段仅显示中国省份和直辖市。

### 5. 跟进记录
- 跟进方式：上门拜访 / 电话 / 微信 / 邮件 / 视频会议 / 入校宣讲 / 方案汇报 / 其他
- 新增：下一步动作、下次跟进日期、阶段。
- 联系人字段按所选“客户名称”过滤，只显示该客户名下的联系人（例如选择“四川职业技术学院”时只显示李雪、王钢）。

### 6. 商机阶段（保留原阶段 ID，兼容存量数据）
| 阶段 ID | 阶段 | 赢率 |
| --- | --- | --- |
| CREATE | 初步接触 | 10% |
| CLEAR_REQUIREMENTS | 需求确认 | 25% |
| SCHEME_VALIDATION | 方案设计 | 45% |
| PROJECT_PROPOSAL_REPORT | 立项申报 | 60% |
| BUSINESS_PROCUREMENT | 招标采购 | 80% |
| SUCCESS | 赢单 | 100% |
| FAIL | 输单 | 0% |

### 7. 仪表盘
- 仪表盘属于企业版功能，本定制版已移除仪表盘路由、菜单、模块配置及角色权限入口。

## 二、实现方式

- `backend/crm/src/main/resources/form/field.json`：新装环境的默认字段与扩展字段（扩展字段标记 `ext_ver: edu-1.0`）；`recordContact` 配置 `combineSearch` 数据源过滤条件。
- `EducationCustomizationService`：已有环境启动时一次性补充扩展字段、调整内置字段名称/选项、调整商机阶段；通过 `sys_parameter` 记录执行标记，不会重复执行：
  - `applyEducationV2`：删除客户行业（`customerIndustry`）与联系人微信（`contactWechat`）字段；客户/线索/商机地区字段设置 `scope=CN`。
  - `applyFollowContactFilter`：将 `recordContact` 的 `combineSearch` 条件关联到当前表单 `recordCustomer` 字段 ID，实现联系人按客户过滤。
- `DataInitService`：注册一次性初始化任务 `init.education.fields` / `init.education.options` / `init.education.stages` / `init.education.v2` / `init.education.follow.contact.filter`。
- 前端仪表盘移除：
  - 删除 `frontend/packages/web/src/router/routes/modules/dashboard.ts`
  - 移除 `pathMap`、`featureRouteMap` 中的仪表盘项
  - `store/modules/app/index.ts` 从模块配置列表过滤 `DASHBOARD`
  - 移除系统模块配置卡片与角色权限中的仪表盘项
- `installer/Dockerfile.education`：公开仓库未包含 MCP/Cockpit 闭源组件，定制镜像跳过这两个组件；启动脚本也做了缺失检测。
- `.github/workflows/education-image.yml`：推送到 `main` 后自动构建并推送镜像到 GHCR。

## 三、构建发布与部署

### 构建记录

| 日期 | 提交 | 内容 | Actions Run |
| --- | --- | --- | --- |
| 2026-12-17 | `543666c` / `b6dfdbf` | 教育行业字段与阶段初始定制、编译修复 | `49969761420`（成功） |
| 2026-12-19 | `ab5e816` | 删除仪表盘、客户行业、联系人微信；地区限中国省市 | `50432838702`（成功） |
| 2026-12-19 | `83b9c7b` | 跟进记录联系人按所选客户过滤 | `50494147734`（成功，最新） |

推送 `main` 后，GitHub Actions 自动构建并推送：

- `ghcr.io/tedyang12345/cordyscrm:education`
- `ghcr.io/tedyang12345/cordyscrm:<commit-sha>`

### 方式 A：NAS 拉取 GHCR 镜像（推荐）

```bash
# 备份
cp -a ~/cordys ~/cordys.bak.$(date +%Y%m%d)

# 拉取并重建容器（保留数据卷）
docker pull ghcr.io/tedyang12345/cordyscrm:education
docker rm -f cordys-crm
docker run -d \
  --name cordys-crm \
  --restart unless-stopped \
  -p 8081:8081 \
  -p 8082:8082 \
  -v ~/cordys:/opt/cordys \
  ghcr.io/tedyang12345/cordyscrm:education

docker logs -f cordys-crm
```

> 如果 GHCR 包为私有，需在 GitHub Packages 页面设为 Public，或在 NAS 上先执行 `docker login ghcr.io`。
> 如果原环境由 docker compose 管理，把 `image:` 改成 `ghcr.io/tedyang12345/cordyscrm:education`，执行 `docker compose pull && docker compose up -d`。

### 方式 B：在 NAS 上本地构建

将源码放到 NAS（需能访问 Docker Hub、Maven 中央仓库、npm 源）：

```bash
docker build -f installer/Dockerfile.education -t cordyscrm:education .
docker rm -f cordys-crm
docker run -d --name cordys-crm --restart unless-stopped \
  -p 8081:8081 -p 8082:8082 -v ~/cordys:/opt/cordys cordyscrm:education
```

### 启动验证

- 查看日志：`docker logs -f cordys-crm`，确认无 `教育行业` 相关报错；
- 进入系统后检查：
  - 客户/联系人/商机/线索/跟进记录表单字段与选项正确；
  - 客户行业、联系人微信字段不存在；
  - 客户/线索/商机“地区”仅显示中国省份和直辖市；
  - 商机阶段为教育项目流程；
  - 仪表盘菜单与入口已移除；
  - 跟进记录选择客户后，联系人弹窗只显示该客户下的联系人；
  - 原有客户、联系人、跟进记录数据可正常查询。

### 升级与故障处理

- 若初始化任务失败：查看启动日志定位；修复后删除 `sys_parameter` 中对应初始化 key 并重启重试；
- 初始化服务会清理 `form_cache` / `field_cache`，如页面仍显示旧配置可重启容器或清理 Redis 缓存；
- 回滚时需同时使用对应日期的数据卷备份，避免数据库结构与旧镜像不兼容。

## 四、数据迁移（已完成）

2026-12-19 已通过开放 API 完成历史数据清洗与导入，脚本与进度位于 `D:\日常任务\crm-import-temp`：

- 客户/院校：179 所
- 联系人：554 位（教师/领队等）
- 跟进记录：200 条
- 清洗口径：剔除职务为学生的联系人、报名信息中“参赛选手”及入住信息中“参赛人员”记录；跟进记录正文不含“学生”“参赛选手”字样。
- 主要脚本：`extract_all.ps1` → `build_import_data.ps1` → `import_crm.ps1`（断点续跑）→ `verify_full.ps1`。

## 五、后续同步官方更新

```bash
git remote add upstream https://github.com/1Panel-dev/CordysCRM.git
git fetch upstream main
git rebase upstream/main
# 解决冲突后推送 fork，Actions 会自动重建镜像
git push origin main
```

冲突时优先保留教育行业定制逻辑（字段定义、一次性初始化任务、仪表盘移除、联系人过滤），并回归验证上述功能。
