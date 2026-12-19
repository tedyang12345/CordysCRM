package cn.cordys.crm.system.service;

import cn.cordys.common.constants.FormKey;
import cn.cordys.common.constants.InternalUser;
import cn.cordys.common.exception.GenericException;
import cn.cordys.common.uid.IDGenerator;
import cn.cordys.common.util.JSON;
import cn.cordys.crm.opportunity.domain.OpportunityStageConfig;
import cn.cordys.crm.system.domain.ModuleField;
import cn.cordys.crm.system.domain.ModuleFieldBlob;
import cn.cordys.crm.system.domain.ModuleForm;
import cn.cordys.crm.system.dto.field.base.OptionProp;
import cn.cordys.mybatis.BaseMapper;
import cn.cordys.mybatis.lambda.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.Strings;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 教育行业定制初始化：院校客户、项目商机、跟进记录等字段与商机阶段
 */
@Service
@Transactional(rollbackFor = Exception.class)
@Slf4j
public class EducationCustomizationService {

    public static final String EDUCATION_EXT_VERSION = "edu-1.0";

    @Resource
    private BaseMapper<ModuleForm> moduleFormMapper;
    @Resource
    private BaseMapper<ModuleField> moduleFieldMapper;
    @Resource
    private BaseMapper<ModuleFieldBlob> moduleFieldBlobMapper;
    @Resource
    private BaseMapper<OpportunityStageConfig> opportunityStageConfigMapper;
    @Resource
    private CacheManager cacheManager;

    @Value("classpath:form/field.json")
    private org.springframework.core.io.Resource fieldResource;

    /**
     * 为已有组织补充教育行业扩展字段（幂等）
     */
    public void initEducationFields() {
        try {
            Map<String, List<Map<String, Object>>> fieldMap = JSON.parseObject(fieldResource.getInputStream(),
                    Map.class);
            fieldMap.forEach((formKey, formFields) -> {
                List<Map<String, Object>> extFields = formFields.stream()
                        .filter(f -> Strings.CS.equals(EDUCATION_EXT_VERSION, String.valueOf(f.get("ext_ver"))))
                        .toList();
                if (extFields.isEmpty()) {
                    return;
                }
                List<ModuleForm> forms = selectFormsByKey(formKey);
                for (ModuleForm form : forms) {
                    initFormExtFields(form, extFields);
                }
            });
        } catch (Exception e) {
            log.error("教育行业扩展字段初始化失败", e);
            throw new GenericException("教育行业扩展字段初始化失败", e);
        }
    }

    private void initFormExtFields(ModuleForm form, List<Map<String, Object>> extFields) {
        LambdaQueryWrapper<ModuleField> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModuleField::getFormId, form.getId());
        List<ModuleField> existingFields = moduleFieldMapper.selectListByLambda(wrapper);
        Set<String> existingKeys = existingFields.stream()
                .map(ModuleField::getInternalKey)
                .collect(Collectors.toSet());
        long pos = existingFields.stream()
                .map(ModuleField::getPos)
                .filter(Objects::nonNull)
                .max(Long::compareTo)
                .orElse(0L) + 1;
        List<ModuleField> addFields = new ArrayList<>();
        List<ModuleFieldBlob> addBlobs = new ArrayList<>();
        for (Map<String, Object> def : extFields) {
            String internalKey = String.valueOf(def.get("internalKey"));
            if (existingKeys.contains(internalKey)) {
                continue;
            }
            ModuleField field = new ModuleField();
            field.setId(IDGenerator.nextStr());
            field.setFormId(form.getId());
            field.setInternalKey(internalKey);
            field.setName(String.valueOf(def.get("name")));
            field.setType(String.valueOf(def.get("type")));
            field.setMobile(Boolean.TRUE.equals(def.get("mobile")));
            field.setPos(pos++);
            field.setCreateUser(InternalUser.ADMIN.getValue());
            field.setCreateTime(System.currentTimeMillis());
            field.setUpdateUser(InternalUser.ADMIN.getValue());
            field.setUpdateTime(System.currentTimeMillis());
            addFields.add(field);

            Map<String, Object> prop = new LinkedHashMap<>(def);
            prop.put("id", field.getId());
            ModuleFieldBlob blob = new ModuleFieldBlob();
            blob.setId(field.getId());
            blob.setProp(JSON.toJSONString(prop));
            addBlobs.add(blob);
        }
        if (!addFields.isEmpty()) {
            moduleFieldMapper.batchInsert(addFields);
            moduleFieldBlobMapper.batchInsert(addBlobs);
            evictFormCache(form.getOrganizationId(), form.getFormKey());
        }
    }

    private void evictFormCache(String orgId, String formKey) {
        if (orgId == null || formKey == null) {
            return;
        }
        for (String cacheName : List.of("form_cache", "field_cache")) {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.evict(orgId + ":" + formKey);
            }
        }
    }

    /**
     * 调整内置字段名称与下拉选项，使其符合教育行业业务
     */
    public void initEducationOptions() {
        // 客户（院校）
        updateField(FormKey.CUSTOMER.getKey(), "customerName", "院校名称", null, null, null);
        updateField(FormKey.CUSTOMER.getKey(), "customerLevel", "客户等级",
                options("A-高意向", "1", "B-中意向", "2", "C-低意向", "3"), null, null);
        updateField(FormKey.CUSTOMER.getKey(), "customerType", "客户类型",
                options("院校", "1", "合作企业", "2", "渠道伙伴", "3", "其他", "4"), null, null);
        updateField(FormKey.CUSTOMER.getKey(), "customerSource", "客户来源",
                options("大赛报名", "1", "转介绍", "2", "官网咨询", "3", "展会", "4",
                        "主动开发", "5", "社交媒体", "6", "广告投放", "7", "其他", "8"),
                "3", "customerOnlineSource");
        updateField(FormKey.CUSTOMER.getKey(), "customerOnlineSource", "线上来源详情",
                options("官网", "1", "公众号", "2", "小程序", "3", "其他", "4"), null, null);

        // 线索
        updateField(FormKey.CLUE.getKey(), "clueName", "院校名称", null, null, null);
        updateField(FormKey.CLUE.getKey(), "clueDemand", "客户需求/项目需求", null, null, null);
        updateField(FormKey.CLUE.getKey(), "clueContactName", "联系人姓名", null, null, null);
        updateField(FormKey.CLUE.getKey(), "clueProgress", "线索进度",
                options("新线索", "1", "已联系", "2", "需求确认", "3", "方案报价", "4",
                        "立项招标", "5", "赢单", "6", "输单", "7"), null, null);
        updateField(FormKey.CLUE.getKey(), "clueSource", "线索来源",
                options("大赛报名", "1", "转介绍", "2", "官网咨询", "3", "展会", "4",
                        "主动开发", "5", "社交媒体", "6", "广告投放", "7", "其他", "8"),
                "3", "clueOnlineSource");
        updateField(FormKey.CLUE.getKey(), "clueOnlineSource", "线上来源详情",
                options("官网", "1", "公众号", "2", "小程序", "3", "其他", "4"), null, null);

        // 商机（项目机会）
        updateField(FormKey.OPPORTUNITY.getKey(), "opportunityName", "项目名称", null, null, null);
        updateField(FormKey.OPPORTUNITY.getKey(), "opportunitySource", "项目来源",
                options("大赛报名", "1", "转介绍", "2", "官网咨询", "3", "展会", "4",
                        "主动开发", "5", "社交媒体", "6", "客户增购", "7", "其他", "8"), null, null);
        updateField(FormKey.OPPORTUNITY.getKey(), "opportunityPrice", "项目预算(元)", null, null, null);
        updateField(FormKey.OPPORTUNITY.getKey(), "opportunityProduct", "意向产品/方案", null, null, null);
        updateField(FormKey.OPPORTUNITY.getKey(), "opportunityEndTime", "预计成交日期", null, null, null);
        updateField(FormKey.OPPORTUNITY.getKey(), "opportunityWinRate", "赢单概率", null, null, null);
        updateField(FormKey.OPPORTUNITY.getKey(), "opportunityRemark", "项目备注", null, null, null);

        // 跟进记录
        updateField(FormKey.FOLLOW_RECORD.getKey(), "recordMethod", "跟进方式",
                options("上门拜访", "1", "电话", "2", "微信", "3", "邮件", "4",
                        "视频会议", "5", "入校宣讲", "6", "方案汇报", "7", "其他", "8"), null, null);
    }

    /**
     * 教育行业定制 v1.1：删除客户行业与联系人微信字段，地区限定为中国省份和直辖市
     */
    public void applyEducationV2() {
        deleteField(FormKey.CUSTOMER.getKey(), "customerIndustry");
        deleteField(FormKey.CONTACT.getKey(), "contactWechat");
        updateLocationScope(FormKey.CUSTOMER.getKey(), "customerArea", "CN");
        updateLocationScope(FormKey.CLUE.getKey(), "clueArea", "CN");
        updateLocationScope(FormKey.OPPORTUNITY.getKey(), "opportunityArea", "CN");
    }

    private void deleteField(String formKey, String internalKey) {
        List<ModuleForm> forms = selectFormsByKey(formKey);
        for (ModuleForm form : forms) {
            LambdaQueryWrapper<ModuleField> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ModuleField::getFormId, form.getId());
            List<ModuleField> fields = moduleFieldMapper.selectListByLambda(wrapper);
            for (ModuleField field : fields) {
                if (!Strings.CS.equals(field.getInternalKey(), internalKey)) {
                    continue;
                }
                moduleFieldBlobMapper.deleteByPrimaryKey(field.getId());
                moduleFieldMapper.deleteByPrimaryKey(field.getId());
                evictFormCache(form.getOrganizationId(), formKey);
            }
        }
    }

    private void updateLocationScope(String formKey, String internalKey, String scope) {
        List<ModuleForm> forms = selectFormsByKey(formKey);
        for (ModuleForm form : forms) {
            LambdaQueryWrapper<ModuleField> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ModuleField::getFormId, form.getId());
            List<ModuleField> fields = moduleFieldMapper.selectListByLambda(wrapper);
            for (ModuleField field : fields) {
                if (!Strings.CS.equals(field.getInternalKey(), internalKey)) {
                    continue;
                }
                ModuleFieldBlob blob = moduleFieldBlobMapper.selectByPrimaryKey(field.getId());
                if (blob == null) {
                    continue;
                }
                Map<String, Object> prop = JSON.parseMap(blob.getProp());
                if (Strings.CS.equals(scope, String.valueOf(prop.get("scope")))) {
                    continue;
                }
                prop.put("scope", scope);
                blob.setProp(JSON.toJSONString(prop));
                moduleFieldBlobMapper.updateById(blob);
                evictFormCache(form.getOrganizationId(), formKey);
            }
        }
    }

    /**
     * 跟进记录的联系人字段按所选客户过滤：只提供该客户名下的联系人
     */
    public void applyFollowContactFilter() {
        for (ModuleForm form : selectFormsByKey(FormKey.FOLLOW_RECORD.getKey())) {
            LambdaQueryWrapper<ModuleField> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ModuleField::getFormId, form.getId());
            List<ModuleField> fields = moduleFieldMapper.selectListByLambda(wrapper);
            ModuleField customerField = null;
            ModuleField contactField = null;
            for (ModuleField field : fields) {
                if (Strings.CS.equals("recordCustomer", field.getInternalKey())) {
                    customerField = field;
                } else if (Strings.CS.equals("recordContact", field.getInternalKey())) {
                    contactField = field;
                }
            }
            if (customerField == null || contactField == null) {
                continue;
            }
            ModuleFieldBlob blob = moduleFieldBlobMapper.selectByPrimaryKey(contactField.getId());
            if (blob == null) {
                continue;
            }
            Map<String, Object> prop = JSON.parseMap(blob.getProp());
            Map<String, Object> condition = new LinkedHashMap<>();
            condition.put("leftFieldId", "customerId");
            condition.put("leftFieldType", "DATA_SOURCE");
            condition.put("operator", "IN");
            condition.put("matchType", "MATCH_FIELD");
            condition.put("rightFieldId", customerField.getId());
            condition.put("rightFieldCustom", false);
            condition.put("rightFieldCustomValue", "");
            condition.put("rightFieldType", "DATA_SOURCE");
            Map<String, Object> combineSearch = new LinkedHashMap<>();
            combineSearch.put("searchMode", "AND");
            combineSearch.put("conditions", List.of(condition));
            prop.put("combineSearch", combineSearch);
            blob.setProp(JSON.toJSONString(prop));
            moduleFieldBlobMapper.updateById(blob);
            evictFormCache(form.getOrganizationId(), FormKey.FOLLOW_RECORD.getKey());
        }
    }

    /**
     * 调整默认商机阶段为教育项目销售流程（保留原阶段ID，兼容存量数据）
     */
    public void initEducationStages() {
        updateStage("CREATE", "初步接触", "10");
        updateStage("CLEAR_REQUIREMENTS", "需求确认", "25");
        updateStage("SCHEME_VALIDATION", "方案设计", "45");
        updateStage("PROJECT_PROPOSAL_REPORT", "立项申报", "60");
        updateStage("BUSINESS_PROCUREMENT", "招标采购", "80");
        updateStage("SUCCESS", "赢单", "100");
        updateStage("FAIL", "输单", "0");
    }

    private void updateStage(String id, String name, String rate) {
        OpportunityStageConfig stage = opportunityStageConfigMapper.selectByPrimaryKey(id);
        if (stage == null) {
            return;
        }
        stage.setName(name);
        stage.setRate(rate);
        stage.setUpdateUser(InternalUser.ADMIN.getValue());
        stage.setUpdateTime(System.currentTimeMillis());
        opportunityStageConfigMapper.updateById(stage);
    }

    private List<ModuleForm> selectFormsByKey(String formKey) {
        LambdaQueryWrapper<ModuleForm> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModuleForm::getFormKey, formKey);
        return moduleFormMapper.selectListByLambda(wrapper);
    }

    private void updateField(String formKey, String internalKey, String name, List<OptionProp> options,
            String controlValue, String controlFieldKey) {
        List<ModuleForm> forms = selectFormsByKey(formKey);
        for (ModuleForm form : forms) {
            LambdaQueryWrapper<ModuleField> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ModuleField::getFormId, form.getId());
            List<ModuleField> fields = moduleFieldMapper.selectListByLambda(wrapper);
            Map<String, ModuleField> fieldMap = new HashMap<>(fields.size());
            fields.forEach(f -> fieldMap.put(f.getInternalKey(), f));
            ModuleField field = fieldMap.get(internalKey);
            if (field == null) {
                continue;
            }
            if (name != null) {
                field.setName(name);
            }
            field.setUpdateUser(InternalUser.ADMIN.getValue());
            field.setUpdateTime(System.currentTimeMillis());
            moduleFieldMapper.updateById(field);

            ModuleFieldBlob blob = moduleFieldBlobMapper.selectByPrimaryKey(field.getId());
            if (blob == null) {
                continue;
            }
            Map<String, Object> prop = JSON.parseMap(blob.getProp());
            if (name != null) {
                prop.put("name", name);
            }
            if (options != null) {
                prop.put("options", options);
                prop.put("customOptions", options);
            }
            if (controlValue != null && controlFieldKey != null) {
                ModuleField controlField = fieldMap.get(controlFieldKey);
                if (controlField != null) {
                    Map<String, Object> rule = new LinkedHashMap<>();
                    rule.put("value", controlValue);
                    rule.put("fieldIds", List.of(controlField.getId()));
                    prop.put("showControlRules", List.of(rule));
                }
            }
            blob.setProp(JSON.toJSONString(prop));
            moduleFieldBlobMapper.updateById(blob);
            evictFormCache(form.getOrganizationId(), formKey);
        }
    }

    private List<OptionProp> options(String... labelValuePairs) {
        List<OptionProp> list = new ArrayList<>();
        for (int i = 0; i + 1 < labelValuePairs.length; i += 2) {
            list.add(new OptionProp(labelValuePairs[i + 1], labelValuePairs[i]));
        }
        return list;
    }
}
