# 教育行业定制版说明（CordysCRM）

本分支在官方 CordysCRM 基础上做教育行业（中高职、职业本科、普通本科院校）项目型销售定制，登录页保持官方原样，重点调整客户/联系人/商机/线索/跟进记录的字段与商机阶段。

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
新增扩展字段：职务/职称、院系/部门、角色（决策人/使用人/影响者/引荐人/其他）、备注。

### 3. 商机（项目机会）
- 内置字段调整：商机名称→**项目名称**、商机来源→**项目来源**、金额→**项目预算(元)**、意向产品→**意向产品/方案**、结束时间→**预计成交日期**、可能性→**赢单概率**、备注信息→**项目备注**。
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
| 阶段 | 赢率 |
| --- | --- |
| 初步接触 | 10% |
| 需求确认 | 25% |
| 方案设计 | 45% |
| 立项申报 | 60% |
| 招标采购 | 80% |
| 赢单 | 100% |
| 输单 | 0% |

### 7. 仪表盘
- 仪表盘属于企业版功能，本定制版已移除仪表盘菜单、路由及模块配置入口。

## 二、实现方式

- `backend/crm/src/main/resources/form/field.json`：新装环境的默认字段与扩展字段（扩展字段标记 `ext_ver: edu-1.0`）。
- `EducationCustomizationService`：已有环境启动时一次性补充扩展字段、调整内置字段名称/选项、调整商机阶段；`applyEducationV2` 负责删除客户行业与联系人微信字段，并将客户/线索/商机地区字段限制为中国省市；`applyFollowContactFilter` 为跟进记录的联系人字段写入按客户过滤的数据源条件；通过 `sys_parameter` 记录执行标记，不会重复执行。
- `DataInitService`：注册上述一次性初始化任务（`init.education.fields` / `init.education.options` / `init.education.stages` / `init.education.v2` / `init.education.follow.contact.filter`）。
- `installer/Dockerfile.education`：公开仓库未包含 MCP/Cockpit 闭源组件，定制镜像跳过这两个组件；启动脚本也做了缺失检测。
- `.github/workflows/education-image.yml`：推送到 `main` 后自动构建并推送镜像到 GHCR。

## 三、构建与部署

### 方式 A：GitHub Actions 自动构建（推荐）
1. 将本仓库改动推送到 `tedyang12345/CordysCRM` 的 `main` 分支。
2. 在 GitHub 仓库 Actions 页面查看 `build-education-image` 工作流执行结果。
3. 镜像地址：`ghcr.io/tedyang12345/cordyscrm:education`。
   - 首次推送后到 GitHub 仓库的 Packages 页面，把该容器包可见性设为 Public；或 NAS 上先 `docker login ghcr.io`。
4. NAS 上备份数据卷后，用新镜像替换原容器（保留原 `~/cordys:/opt/cordys` 卷）：

```bash
# 备份
cp -a ~/cordys ~/cordys.bak.$(date +%Y%m%d)

# 拉取并重建容器（示例）
docker pull ghcr.io/tedyang12345/cordyscrm:education
docker rm -f cordys-crm
docker run -d \
  --name cordys-crm \
  --restart unless-stopped \
  -p 8081:8081 \
  -p 8082:8082 \
  -v ~/cordys:/opt/cordys \
  ghcr.io/tedyang12345/cordyscrm:education
```

> 如果原来是 docker compose 管理，把 `image:` 改成 `ghcr.io/tedyang12345/cordyscrm:education`，执行 `docker compose pull && docker compose up -d`。

### 方式 B：在 NAS 上本地构建
将源码放到 NAS（需能访问 Docker Hub、Maven 中央仓库、npm 源）：

```bash
docker build -f installer/Dockerfile.education -t cordyscrm:education .
docker rm -f cordys-crm
docker run -d --name cordys-crm --restart unless-stopped \
  -p 8081:8081 -p 8082:8082 -v ~/cordys:/opt/cordys cordyscrm:education
```

### 首次启动验证
- 查看日志：`docker logs -f cordys-crm`，确认无 `教育行业` 相关报错。
- 进入系统后打开 客户/联系人/商机/线索/跟进记录 的表单设置或新增页，应能看到新增字段与下拉选项；商机阶段应为教育项目流程。
- 如已有旧数据，字段与阶段为增量修改；阶段 ID 未变，旧商机不会丢失。

## 四、后续同步官方更新

```bash
git remote add upstream https://github.com/1Panel-dev/CordysCRM.git
git fetch upstream main
git rebase upstream/main
# 解决冲突后推送 fork，Actions 会自动重建镜像
```

## 五、数据导入（288 位教师）
建议在部署完成后：
1. 进入「客户」/「联系人」页面下载导入模板（模板会自动包含本定制版的新字段）。
2. 客户按学校去重后导入（约 103 所院校），联系人按教师导入（288 人），来源选「大赛报名」。
3. 若需要自动化导入 288 位教师与跟进记录，可在提供运行中系统访问方式后通过开放 API/导入接口批量处理。
