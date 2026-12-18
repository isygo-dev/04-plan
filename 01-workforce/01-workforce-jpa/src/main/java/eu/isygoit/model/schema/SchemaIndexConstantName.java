package eu.isygoit.model.schema;

/**
 * The interface Schema index constant name.
 * Declares all @Index constant names.
 */
public interface SchemaIndexConstantName {

    /* ================================================================
     * KMS KEY VERSION
     * ================================================================ */
    String IDX_KMS_KEY_VERSION_TENANT_KEY = "IDX_KMS_KEY_VERSION_TENANT_KEY";
    String IDX_KMS_KEY_VERSION_STATUS = "IDX_KMS_KEY_VERSION_STATUS";
    String IDX_KMS_KEY_VERSION_ROTATION_DATE = "IDX_KMS_KEY_VERSION_ROTATION_DATE";

    /* ================================================================
     * KMS KEY
     * ================================================================ */
    String IDX_KMS_KEY_TENANT_STATUS = "IDX_KMS_KEY_TENANT_STATUS";
    String IDX_KMS_KEY_ALIAS = "IDX_KMS_KEY_ALIAS";
    String IDX_KMS_KEY_IMPORTED = "IDX_KMS_KEY_IMPORTED";
    String IDX_KMS_KEY_EXPIRATION = "IDX_KMS_KEY_EXPIRATION";
    String IDX_KMS_KEY_KEY_STORE = "IDX_KMS_KEY_KEY_STORE";
    String IDX_KMS_KEY_PRIMARY_KEY_ID = "IDX_KMS_KEY_PRIMARY_KEY_ID";
    String IDX_KMS_KEY_REGION = "IDX_KMS_KEY_REGION";

    /* ================================================================
     * KMS KEY GRANT
     * ================================================================ */
    String IDX_KMS_KEY_GRANT_KEY_ID = "IDX_KMS_KEY_GRANT_KEY_ID";
    String IDX_KMS_KEY_GRANT_PRINCIPAL = "IDX_KMS_KEY_GRANT_PRINCIPAL";
    String IDX_KMS_KEY_GRANT_STATUS = "IDX_KMS_KEY_GRANT_STATUS";

    /* ================================================================
     * KMS KEY POLICY
     * ================================================================ */
    String IDX_KMS_KEY_POLICY_KEY_ID = "IDX_KMS_KEY_POLICY_KEY_ID";

    /* ================================================================
     * KMS AUDIT LOG
     * ================================================================ */
    String IDX_KMS_AUDIT_LOG_KEY_ID = "IDX_KMS_AUDIT_LOG_KEY_ID";
    String IDX_KMS_AUDIT_LOG_TENANT_ACTION = "IDX_KMS_AUDIT_LOG_TENANT_ACTION";
    String IDX_KMS_AUDIT_LOG_TIMESTAMP = "IDX_KMS_AUDIT_LOG_TIMESTAMP";
    String IDX_KMS_AUDIT_LOG_PRINCIPAL = "IDX_KMS_AUDIT_LOG_PRINCIPAL";

    /* ================================================================
     * KMS ALIAS
     * ================================================================ */
    String IDX_ALIAS_TENANT = "IDX_ALIAS_TENANT";
    String IDX_ALIAS_KEY_ID = "IDX_ALIAS_KEY_ID";
    String IDX_ALIAS_NAME = "IDX_ALIAS_NAME";

    /* ================================================================
     * KMS TAG
     * ================================================================ */
    String IDX_TAG_TENANT = "IDX_TAG_TENANT";
    String IDX_TAG_KEY_ID = "IDX_TAG_KEY_ID";
    String IDX_TAG_TAG_KEY = "IDX_TAG_TAG_KEY";
    String IDX_TAG_TENANT_KEY = "IDX_TAG_TENANT_KEY";

    /* ================================================================
     * CUSTOM KEY STORE
     * ================================================================ */
    String IDX_CUSTOM_KEY_STORE_TENANT = "IDX_CUSTOM_KEY_STORE_TENANT";
    String IDX_CUSTOM_KEY_STORE_STATUS = "IDX_CUSTOM_KEY_STORE_STATUS";
    String IDX_CUSTOM_KEY_STORE_TYPE = "IDX_CUSTOM_KEY_STORE_TYPE";

    /* ================================================================
     * Workforce domain — school
     * ================================================================ */
    String IDX_SCHOOL_YEAR_TENANT = "IDX_SCHOOL_YEAR_TENANT";
    String IDX_SCHOOL_CLASS_TENANT = "IDX_SCHOOL_CLASS_TENANT";
    String IDX_SCHOOL_CLASS_LEVEL = "IDX_SCHOOL_CLASS_LEVEL";
    String IDX_SCHOOL_CLASS_YEAR = "IDX_SCHOOL_CLASS_YEAR";
    String IDX_TEACHER_TENANT = "IDX_TEACHER_TENANT";
    String IDX_SITE_TENANT = "IDX_SITE_TENANT";
    String IDX_SITE_ACTIVE = "IDX_SITE_ACTIVE";
    String IDX_POSITION_TENANT = "IDX_POSITION_TENANT";
    String IDX_POSITION_SITE = "IDX_POSITION_SITE";
    String IDX_MACHINE_TENANT_SITE = "IDX_MACHINE_TENANT_SITE";
    String IDX_MACHINE_SHIFT_REQ_TENANT_MACHINE = "IDX_MACHINE_SHIFT_REQ_TENANT_MACHINE";
    String IDX_SKILL_TENANT = "IDX_SKILL_TENANT";
    String IDX_QUALIFICATION_TENANT = "IDX_QUALIFICATION_TENANT";
    String IDX_TEAM_TENANT = "IDX_TEAM_TENANT";
    String IDX_TEAM_SITE = "IDX_TEAM_SITE";
    String IDX_RULE_SET_TENANT = "IDX_RULE_SET_TENANT";
    String IDX_CONTRACT_TENANT_EMPLOYEE = "IDX_CONTRACT_TENANT_EMPLOYEE";
    String IDX_ENROLLMENT_TENANT = "IDX_ENROLLMENT_TENANT";
    String IDX_ENROLLMENT_EMPLOYEE = "IDX_ENROLLMENT_EMPLOYEE";
    String IDX_ENROLLMENT_YEAR = "IDX_ENROLLMENT_YEAR";
    String IDX_ADMISSION_PROSPECT_TENANT_COHORT = "IDX_ADM_PROSPECT_TENANT_COHORT";
    String IDX_ADMISSION_PROSPECT_SOURCE_CAMPAIGN = "IDX_ADM_PROSPECT_SOURCE_CAMPAIGN";
    String IDX_ASSIGNMENT_ENROLLMENT = "IDX_ASSIGNMENT_ENROLLMENT";
    String IDX_ASSIGNMENT_CLASS = "IDX_ASSIGNMENT_CLASS";
    String IDX_TIME_TABLE_CLASS = "IDX_TIME_TABLE_CLASS";
    String IDX_TIME_TABLE_PLAN_RUN_TENANT_YEAR = "IDX_TT_PLAN_RUN_TENANT_YEAR";
    String IDX_TIME_TABLE_PLAN_RUN_ID = "IDX_TT_PLAN_RUN_ID";
    String IDX_TIME_TABLE_CONFIG_YEAR = "IDX_TIME_TABLE_CONFIG_YEAR";
    String IDX_TIME_TABLE_DAY_PATTERN = "IDX_TIME_TABLE_DAY_PATTERN";
    String IDX_CAL_EXCEPTION_YEAR_DATE = "IDX_CAL_EXCEPTION_YEAR_DATE";
    String IDX_TEACHING_GROUP_TENANT_YEAR = "IDX_TEACHING_GROUP_TENANT_YEAR";
    String IDX_TEACHING_REQUIREMENT_TENANT_YEAR = "IDX_TEACHING_REQUIREMENT_TENANT_YEAR";
    String IDX_TEACHING_REQUIREMENT_LEVEL = "IDX_TEACHING_REQUIREMENT_LEVEL";
    String IDX_REQUIREMENT_EQUIPMENT = "IDX_REQUIREMENT_EQUIPMENT";
    String IDX_TEACHER_PLANNING_PROFILE_TENANT_YEAR = "IDX_TEACHER_PLANNING_PROFILE_TENANT_YEAR";
    String IDX_TEACHER_PLANNING_PROFILE_TEACHER = "IDX_TEACHER_PLANNING_PROFILE_TEACHER";
    String IDX_TEACHING_GROUP_CLASS = "IDX_TEACHING_GROUP_CLASS";
    String IDX_CLASS_TEACHING_GROUP = "IDX_CLASS_TEACHING_GROUP";
    String IDX_TEACHING_GROUP_EMPLOYEE = "IDX_TEACHING_GROUP_EMPLOYEE";
    String IDX_EMPLOYEE_TEACHING_GROUP = "IDX_EMPLOYEE_TEACHING_GROUP";
    String IDX_SLOT_TIME_TABLE = "IDX_SLOT_TIME_TABLE";
    String IDX_SLOT_SUBJECT = "IDX_SLOT_SUBJECT";
    String IDX_SLOT_TEACHER = "IDX_SLOT_TEACHER";
    String IDX_SLOT_TEACHING_REQUIREMENT = "IDX_SLOT_TEACHING_REQUIREMENT";
    String IDX_SLOT_ROOM = "IDX_SLOT_ROOM";
    String IDX_PAYMENT_ENROLLMENT = "IDX_PAYMENT_ENROLLMENT";
    String IDX_LINE_ITEM_BUDGET = "IDX_LINE_ITEM_BUDGET";
    String IDX_ALLOCATION_BUDGET = "IDX_ALLOCATION_BUDGET";
    String IDX_ALLOCATION_TARGET = "IDX_ALLOCATION_TARGET";
    String IDX_MILESTONE_PROJECT = "IDX_MILESTONE_PROJECT";
    String IDX_QUESTION_SURVEY = "IDX_QUESTION_SURVEY";
    String IDX_ANSWER_QUESTION = "IDX_ANSWER_QUESTION";
    String IDX_RECEIPT_MESSAGE = "IDX_RECEIPT_MESSAGE";

    /* ================================================================
     * Audit
     * ================================================================ */
    String IDX_AUDIT_LOG_TENANT = "IDX_AUDIT_LOG_TENANT";
    String IDX_AUDIT_LOG_USER = "IDX_AUDIT_LOG_USER";
    String IDX_AUDIT_LOG_ACTION = "IDX_AUDIT_LOG_ACTION";
    String IDX_AUDIT_LOG_TIMESTAMP = "IDX_AUDIT_LOG_TIMESTAMP";

    /* ================================================================
     * School level / academic period
     * ================================================================ */
    String IDX_SCHOOL_LEVEL_TENANT = "IDX_SCHOOL_LEVEL_TENANT";
    String IDX_SCHOOL_LEVEL_CYCLE = "IDX_SCHOOL_LEVEL_CYCLE";
    String IDX_ACADEMIC_PERIOD_TENANT = "IDX_ACADEMIC_PERIOD_TENANT";
    String IDX_ACADEMIC_PERIOD_SCHOOL_YEAR = "IDX_ACADEMIC_PERIOD_SCHOOL_YEAR";

    /* ================================================================
     * Resource / budget
     * ================================================================ */
    String IDX_RESOURCE_TENANT_CATEGORY = "IDX_RESOURCE_TENANT_CATEGORY";
    String IDX_RESOURCE_TENANT_STATUS = "IDX_RESOURCE_TENANT_STATUS";
    String IDX_RESOURCE_TENANT_CLASS = "IDX_RESOURCE_TENANT_CLASS";
    String IDX_RESOURCE_TENANT_SERVICE = "IDX_RESOURCE_TENANT_SERVICE";
    String IDX_BUDGET_TENANT_CODE = "idx_budget_tenant_code";
    String IDX_BUDGET_TENANT_YEAR = "idx_budget_tenant_year";
    String IDX_BUDGET_TENANT_STATUS = "idx_budget_tenant_status";
    String IDX_BUDGET_TENANT_CATEGORY = "idx_budget_tenant_category";
    String IDX_BUDGET_TENANT_PROJECT = "idx_budget_tenant_project";
    String IDX_LINE_ITEM_TENANT_BUDGET = "IDX_LINE_ITEM_TENANT_BUDGET";
    String IDX_LINE_ITEM_TENANT_TYPE = "IDX_LINE_ITEM_TENANT_TYPE";
    String IDX_LINE_ITEM_TENANT_CATEGORY = "IDX_LINE_ITEM_TENANT_CATEGORY";
    String IDX_LINE_ITEM_TENANT_DUE_DATE = "IDX_LINE_ITEM_TENANT_DUE_DATE";
    String IDX_LINE_ITEM_RESOURCE = "IDX_LINE_ITEM_RESOURCE";
    String IDX_ALLOCATION_TENANT_BUDGET = "IDX_ALLOCATION_TENANT_BUDGET";
    String IDX_ALLOCATION_TENANT_TARGET = "IDX_ALLOCATION_TENANT_TARGET";

    /* ================================================================
     * Staff
     * ================================================================ */
    String IDX_STAFF_TENANT = "IDX_STAFF_TENANT";
    String IDX_STAFF_CODE = "IDX_STAFF_CODE";
    String IDX_STAFF_MAIN_SUBJECT = "IDX_STAFF_MAIN_SUBJECT";
    String IDX_STAFF_CATEGORY = "IDX_STAFF_CATEGORY";
    String IDX_STAFF_ACTIVE = "IDX_STAFF_ACTIVE";

    /* ================================================================
     * Employee
     * ================================================================ */
    String IDX_EMPLOYEE_TENANT = "IDX_EMPLOYEE_TENANT";
    String IDX_EMPLOYEE_CODE = "IDX_EMPLOYEE_CODE";
    String IDX_EMPLOYEE_CATEGORY = "IDX_EMPLOYEE_CATEGORY";
    String IDX_EMPLOYEE_STATUS = "IDX_EMPLOYEE_STATUS";

    /* ================================================================
     * Parent
     * ================================================================ */
    String IDX_PARENT_TENANT = "IDX_PARENT_TENANT";
    String IDX_PARENT_CODE = "IDX_PARENT_CODE";
    String IDX_PARENT_STATUS = "IDX_PARENT_STATUS";

    /* ================================================================
     * EmployeeParentLink
     * ================================================================ */
    String IDX_SPL_EMPLOYEE = "IDX_SPL_EMPLOYEE";
    String IDX_SPL_FATHER = "IDX_SPL_FATHER";
    String IDX_SPL_MOTHER = "IDX_SPL_MOTHER";

    /* ================================================================
     * Department / Service
     * ================================================================ */
    String IDX_DEPARTMENT_TENANT = "IDX_DEPARTMENT_TENANT";
    String IDX_DEPARTMENT_STATUS = "IDX_DEPARTMENT_STATUS";
    String IDX_DEPARTMENT_TYPE = "IDX_DEPARTMENT_TYPE";
    String IDX_SERVICE_TENANT = "IDX_SERVICE_TENANT";
    String IDX_SERVICE_DEPARTMENT = "IDX_SERVICE_DEPARTMENT";
    String IDX_SERVICE_STATUS = "IDX_SERVICE_STATUS";
    String IDX_SERVICE_TYPE = "IDX_SERVICE_TYPE";
    String IDX_SCHOOL_SECTION_TENANT = "IDX_SCHOOL_SECTION_TENANT";
    String IDX_SCHOOL_CLASS_SECTION = "IDX_SCHOOL_CLASS_SECTION";
    String IDX_SUBJECT_FOR_LEVEL_LEVEL = "IDX_SUBJECT_FOR_LEVEL_LEVEL";
    String IDX_SUBJECT_FOR_LEVEL_SUBJECT = "IDX_SUBJECT_FOR_LEVEL_SUBJECT";

    /* ================================================================
     * Pedagogical review
     * ================================================================ */
    String IDX_ACADEMIC_GRADING_POLICY_TENANT_STATE = "IDX_GRADING_POLICY_TENANT_STATE";
    String IDX_PEDAGOGICAL_ASSESSMENT_TENANT_PERIOD = "IDX_PED_ASSESSMENT_TENANT_PERIOD";
    String IDX_ACADEMIC_ASSESSMENT_RESULT = "IDX_ASSESSMENT_RESULT_ASSESSMENT";
    String IDX_PEDAGOGICAL_ACTION_REEVALUATION_PERIOD = "IDX_PED_ACTION_TENANT_REEVALUATION";
    String IDX_STATUS_CHANGE_SUBJECT = "IDX_STATUS_CHANGE_SUBJECT";

    String IDX_ADMISSION_PROSPECT_TENANT_EMAIL = "IDX_ADMISSION_PROSPECT_TENANT_EMAIL";
    String IDX_ADMISSION_PROSPECT_TENANT_STAGE = "IDX_ADMISSION_PROSPECT_TENANT_STAGE";
    String IDX_ADMISSION_PROSPECT_TENANT_INQUIRY_DATE = "IDX_ADMISSION_PROSPECT_TENANT_INQUIRY_DATE";
    String IDX_ADMISSION_PROSPECT_TENANT_GROUP = "IDX_ADMISSION_PROSPECT_TENANT_GROUP";
    String UQ_ADMISSION_PROSPECT_TENANT_COHORT_EMAIL = "UQ_ADMISSION_PROSPECT_TENANT_COHORT_EMAIL";
    String IDX_ADMISSION_PROSPECT_GROUP_TENANT_STATUS = "IDX_ADMISSION_PROSPECT_GROUP_TENANT_STATUS";
    String IDX_ADMISSION_PROSPECT_GROUP_TENANT_SOURCE_CAMPAIGN = "IDX_ADMISSION_PROSPECT_GROUP_TENANT_SOURCE_CAMPAIGN";
    String IDX_STAGE_HISTORY_PROSPECT_CHANGED_AT = "IDX_STAGE_HISTORY_PROSPECT_CHANGED_AT";
    String IDX_STAGE_HISTORY_TENANT_TO_STAGE = "IDX_STAGE_HISTORY_TENANT_TO_STAGE";
    String IDX_PROSPECT_ACTIVITY_PROSPECT_OCCURRED = "IDX_PROSPECT_ACTIVITY_PROSPECT_OCCURRED";
    String IDX_PROSPECT_ACTIVITY_TENANT_TYPE_OCCURRED = "IDX_PROSPECT_ACTIVITY_TENANT_TYPE_OCCURRED";
    String IDX_CONSENT_EVENT_PROSPECT_TYPE_OCCURRED = "IDX_CONSENT_EVENT_PROSPECT_TYPE_OCCURRED";
    String IDX_AVAIL_TENANT_EMPLOYEE = "IDX_AVAIL_TENANT_EMPLOYEE";
    String IDX_BLOCK_TENANT_EMPLOYEE = "IDX_BLOCK_TENANT_EMPLOYEE";
    String IDX_LEAVE_TYPE_TENANT = "IDX_LEAVE_TYPE_TENANT";
    String IDX_LEAVE_REQ_TENANT_EMPLOYEE = "IDX_LEAVE_REQ_TENANT_EMPLOYEE";
    String IDX_PREFERENCE_TENANT_EMPLOYEE = "IDX_PREFERENCE_TENANT_EMPLOYEE";
    String IDX_CALENDAR_TENANT_SITE_DATE = "IDX_CALENDAR_TENANT_SITE_DATE";
    String IDX_SCHEDULE_TENANT_SITE_PERIOD = "IDX_SCHEDULE_TENANT_SITE_PERIOD";
    String IDX_SCHEDULE_ASSIGNMENT_TENANT = "IDX_SCHEDULE_ASSIGNMENT_TENANT";
    String IDX_SCHEDULE_ASSIGNMENT_SOURCE = "IDX_SCHEDULE_ASSIGNMENT_SOURCE";
    String IDX_SCHEDULE_FINDING_TENANT = "IDX_SCHEDULE_FINDING_TENANT";
}
