package io.hiwepy.boot.sample.exception;

import io.ddd4j.core.api.R;
import io.ddd4j.core.api.CustomApiCode;
import io.ddd4j.core.exception.BizRuntimeException;
import org.springframework.extension.context.NestedMessageSource;
import org.springframework.extension.utils.SpringContextUtils;
import org.springframework.context.i18n.LocaleContextHolder;

/**
 * 1、通用异常参数枚举
 * a、国际化key 是大写的字符 _ 拼接，统一使用小写的如，api.not.start
 * b、变量按服务区分，统一加上服务名， 比如 third.api.fail 就是 third 服务的，user.info.save.fail 就表示 user 服务的
 * c、编码按服务进行分段，比如
 * common：10000 - 20000，
 * user：20000+
 */
public enum BizExceptionCode implements CustomApiCode {

    // common

    /** 签名信息缺失，消息键 {@code 1403}。 */
    SIGN_MISSING("1403", 1403, "Signature information missing", "签名信息缺失"),

    /** 请求成功，消息键 {@code SUCCESS}。 */
    SUCCESS_V1("SUCCESS", 200, "success", "SUCCESS"),
    /** 请求失败，消息键 {@code FAILED}。 */
    FAILED("FAILED", 1000, "failed", "失败"),
    /** 重复提交，消息键 {@code REPEATED}。 */
    REPEATED("REPEATED", 2000, "repeated submit", "repeated submit"),
    /** 未找到记录，消息键 {@code data.not.found}。 */
    DATA_NOT_FOUND("data.not.found", 10000, "", "未找到记录"),
    /** 系统错误，消息键 {@code system.error}。 */
    SYSTEM_ERROR("system.error", 9999, "system error", "流量过大系统开小差啦，请尝试重新发起"),
    /** 系统正在维护，消息键 {@code system.upgrading}。 */
    SYSTEM_UPGRADING("system.upgrading", 9999, "服务正在升级维护...，请稍后再试！", "服务正在升级维护...，请稍后再试！"),
    /** 依赖服务正在维护，消息键 {@code system.depend.upgrading}。 */
    SYSTEM_DEPEND_UPGRADING("system.depend.upgrading", 9999, "依赖服务正在升级维护...，请稍后再试！", "依赖服务正在升级维护...，请稍后再试！"),

    /** 远程调用失败，消息键 {@code remote.invoke.error}。 */
    REMOTE_INVOKE_ERROR("remote.invoke.error", 9998, "remoteInvokeError", "远程调用失败"),
    /** messageKey不能为空，消息键 {@code message.key.is.null}。 */
    MESSAGE_KEY_IS_NULL("message.key.is.null", 9997, "messageKeyIsNull", "messageKey不能为空"),
    /** 数据库过滤条件已存在，消息键 {@code database.filters.exists}。 */
    DATABASE_FILTERS_EXISTS("database.filters.exists", 9996, "", ""),
    /** 缺少请求参数，消息键 {@code param.not.exists}。 */
    PARAM_NOT_EXISTS("param.not.exists", 9995, "", ""),

    // 短信相关
    /** 请选择国家或地区，消息键 {@code sms.send.region.required}。 */
    SMS_SEND_REGION_REQUIRED("sms.send.region.required", 1502, "sms send region required", "请选择国家或地区"),
    /** 手机号码不合法，消息键 {@code sms.phone.error}。 */
    SMS_PHONE_ERROR("sms.phone.error", 1502, "sms send region required", "手机号码不合法"),
    /** 验证码发送次数已超过上限，消息键 {@code sms.phone.max.error}。 */
    SMS_PHONE_MAX_ERROR("sms.phone.max.error", 1504, "phone is error", "验证码发送次数已超过上限"),
    /** 验证码发送失败请重试，消息键 {@code sms.send.backlist.limit}。 */
    SMS_ERROR("sms.send.backlist.limit", 1505, "sms error", "验证码发送失败请重试"),
    /** 验证码验证失败，消息键 {@code sms.check.fail}。 */
    SMS_CODE_ERROR("sms.check.fail", 1506, "code is error", "验证码验证失败"),

    /** 登录设备已被禁用，消息键 {@code login.device.ban}。 */
    DEVICE_BAN("login.device.ban", 20017, "Your device has been banned from logging in, please contact customer service",
            "该设备已封禁，请联系客服"),
    /** 签名过期，消息键 {@code login.token.expired}。 */
    SIGN_EXPIRED("login.token.expired", 20018, "Sign expired,Please log in again", "签名过期"),

    // 用户相关 30000-40000
    /** 保存用户信息失败，消息键 {@code user.info.save.fail}。 */
    SAVE_USER_INFO_FAIL("user.info.save.fail", 30000, "保存用户信息失败", ""),
    /** 用户信息不存在，消息键 {@code user.info.is.not.exsit}。 */
    USER_INFO_IS_NOT_EXSIT("user.info.is.not.exsit", 30001, "用户信息不存在", ""),
    /** 应用用户状态异常，消息键 {@code APP.USER.STATUS.ERROR}。 */
    APP_USER_STATUS_ERROR("APP.USER.STATUS.ERROR", 40001, "应用用户状态异常", ""),
    /** 应用用户申请无权限，消息键 {@code app.user.apply.no.permission}。 */
    APP_USER_APPLY_NO_PERMISSION("app.user.apply.no.permission", 40002, "应用用户申请无权限", ""),
    /** 应用未指定归属组织机构，消息键 {@code app.owner.org.no.exsit}。 */
    APP_OWNER_ORG_NOT_EXSIT("app.owner.org.no.exsit", 40002, "应用未指定归属组织机构", ""),
    /** 应用上架申请记录不存在，消息键 {@code app.publish.apply.no.exsit}。 */
    APP_PUBLISH_APPLY_NOT_EXSIT("app.publish.apply.no.exsit", 40002, "应用上架申请记录不存在", ""),
    /** 应用上架申请已经在审核中，请勿重复操作，消息键 {@code app.publish.apply.in.auditing}。 */
    APP_PUBLISH_APPLY_IN_AUDITING("app.publish.apply.in.auditing", 40002, "应用上架申请已经在审核中，请勿重复操作", ""),
    /** 你没有该应用的上架审核权限，消息键 {@code app.publish.audit.no.permission}。 */
    APP_PUBLISH_AUDIT_NO_PERMISSION("app.publish.audit.no.permission", 40002, "你没有该应用的上架审核权限", ""),

    /** 应用不存在，消息键 {@code app.is.not.exsit}。 */
    APP_IS_NOT_EXSIT("app.is.not.exsit", 40002, "应用不存在", ""),
    /** 身份异常，消息键 {@code identity.error}。 */
    IDENTITY_ERROR("identity.error", 80002, "身份异常", ""),
    /** 权限异常，消息键 {@code role.error}。 */
    ROLE_ERROR("role.error", 80003, "权限异常", ""),
    /** 服务机构不匹配，消息键 {@code app.user.apply.no.dept}。 */
    APP_USER_APPLY_NO_DEPT_PERMISSION("app.user.apply.no.dept", 40003, "服务机构不匹配", ""),
    /** 服务对象不匹配，消息键 {@code app.user.apply.no.scope}。 */
    APP_USER_APPLY_NO_SCOPE_PERMISSION("app.user.apply.no.scope", 40004, "服务对象不匹配", ""),
    /** 应用使用申请已经在审核中，请勿重复操作，消息键 {@code app.user.apply.in.auditing}。 */
    APP_USER_APPLY_IN_AUDITING("app.user.apply.in.auditing", 40004, "应用使用申请已经在审核中，请勿重复操作", ""),
    /** 应用使用申请已经审核通过，不允许修改，消息键 {@code app.user.apply.is.pass}。 */
    APP_USER_APPLY_IS_PASS("app.user.apply.is.pass", 40004, "应用使用申请已经审核通过，不允许修改", ""),
    /** 应用状态异常，消息键 {@code app.status.error}。 */
    APP_STATUS_ERROR("app.status.error", 40003, "应用状态异常", "应用状态异常"),

    /** 你没有应用使用申请授权审核权限，消息键 {@code app.user.audit.no.permission}。 */
    APP_USER_AUDIT_NO_PERMISSION("app.user.audit.no.permission", 40002, "你没有应用使用申请授权审核权限", ""),

    /** 此用户没有身份信息，消息键 {@code app.user.has.no.identity}。 */
    APP_USER_HAS_NO_IDENTITY("app.user.has.no.identity", 40005, "此用户没有身份信息", ""),

    /** 应用未上架，消息键 {@code app.not.publish}。 */
    APP_NOT_PUBLISH("app.not.publish", 40006, "应用未上架", "应用未上架"),
    /** 当前组织机构未上架该应用，消息键 {@code app.not.publish}。 */
    APP_ORG_NOT_PUBLISH("app.not.publish", 40006, "当前组织机构未上架该应用", "当前组织机构未上架该应用"),

    /** 机构钉钉信息未配置，消息键 {@code dingding.not.config}。 */
    DINGDING_NOT_CONFIG("dingding.not.config", 40007, "机构钉钉信息未配置", "机构钉钉信息未配置"),
    /** 应用级别有误，消息键 {@code app.level.error}。 */
    APP_LEVEL_TYPE_ERROR("app.level.error", 40008, "应用级别有误", "应用级别有误"),
    /** 已申请应用机构权限，消息键 {@code app.org.apply.already}。 */
    APP_ORG_APPLY_ALREADY("app.org.apply.already", 40009, "已申请应用机构权限", "已申请应用机构权限"),
    /** 已通过应用机构权限，消息键 {@code app.org.pass.already}。 */
    APP_ORG_PASS_ALREADY("app.org.pass.already", 40010, "已通过应用机构权限", "已通过应用机构权限"),
    /** 应用clientId已经存在，请关闭页面重新尝试，消息键 {@code app.clientId.exsit}。 */
    APP_CLIENTID_EXSIT("app.clientId.exsit", 40011, "应用clientId已经存在，请关闭页面重新尝试", ""),
    /** 应用归属机构不可为空，消息键 {@code app.owner.org.required}。 */
    APP_OWNER_ORG_REQUIRED("app.owner.org.required", 40012, "应用归属机构不可为空", "应用归属机构不可为空"),


    /** 未找到应用申请记录，消息键 {@code app.task.not.exsit}。 */
    APP_TASK_NOT_EXSIT("app.task.not.exsit", 50001, "未找到应用申请记录", "未找到应用申请记录"),
    /** 清单状态异常，消息键 {@code app.task.status.error}。 */
    APP_TASK_STATUS_ERROR("app.task.status.error", 50002, "清单状态异常", "清单状态异常"),
    /** 存在已提交清单，消息键 {@code app_task.status.apply.exist}。 */
    APP_TASK_STATUS_APPLY_EXIST("app_task.status.apply.exist", 50003, "存在已提交清单", "存在已提交清单"),
    /** 数据仓连接失败，消息键 {@code app.task.dbus.error}。 */
    APP_TASK_DBUS_ERROR("app.task.dbus.error", 50005, "数据仓连接失败", "数据仓连接失败"),
    /** 清单明细空，消息键 {@code app.task.info.empt}。 */
    APP_TASK_INFO_EMPT("app.task.info.empt", 50006, "清单明细空", "清单明细空"),

    /** 钉钉分组不存在，消息键 {@code dingding.app.group.dict.not.exist}。 */
    DINGDING_APP_GROUP_DICT_NOT_EXIST("dingding.app.group.dict.not.exist", 50001, "钉钉分组不存在", "钉钉分组不存在"),
    /** 钉钉分组已存在，消息键 {@code dingding.app.group.dict.name.exist}。 */
    DINGDING_APP_GROUP_DICT_NAME_EXIST("dingding.app.group.dict.name.exist", 50002, "钉钉分组已存在", "钉钉分组已存在"),
    ;

    /**
     * 国际化Key
     */
    private final String i18nKey;

    /**
     * 错误编号
     */
    private final int errorCode;

    /**
     * 错误信息
     */
    private final String errorMsg;

    /**
     * 错误描述
     */
    private final String desc;


    private BizExceptionCode(String i18nKey, int errorCode, String errorMsg, String desc) {
        this.i18nKey = i18nKey;
        this.errorCode = errorCode;
        this.errorMsg = errorMsg;
        this.desc = desc;
    }

    /**
     * 根据错误码查找并抛出业务异常。
     * @param errorCode 业务错误码
     */
    public static void throwByErrorcode(Integer errorCode) {
        getByErrorcode(errorCode).throwException();
    }

    /**
     * 用响应中的错误码和消息抛出业务异常。
     * @param response 接口响应
     */
    public static void throwByResponse(R<?> response) {
        throw new BizRuntimeException(Integer.valueOf(String.valueOf(response.getCode())), response.getMsg());
    }

    /**
     * {@return 业务错误码对应的枚举项}
     * @param errorCode 业务错误码
     */
    public static BizExceptionCode getByErrorcode(Integer errorCode) {
        if (errorCode == null) {
            return BizExceptionCode.SYSTEM_ERROR;
        }
        BizExceptionCode[] errorCodes = values();

        for (BizExceptionCode bizErrorCode : errorCodes) {
            if (errorCode.equals(bizErrorCode.getErrorCode())) {
                return bizErrorCode;
            }
        }
        return BizExceptionCode.SYSTEM_ERROR;
    }

    /** 抛出当前错误码对应的业务异常。 */
    public void throwException() {
        throw this.asException();
    }

    /** {@return 包含当前业务错误码和消息的异常} */
    public BizRuntimeException asException() {
        return new BizRuntimeException(this.getErrorCode(), this.getI18nKey(), this.getErrorMsg());
    }

    /**
     * 1、根据异常枚举构建接口返回对象
     *
     * @param <T> 接口约定的响应数据类型
     * @param args 额外参数
     * @return 接口返回对象
     */
    public <T> R<T> asResponse(Object... args) {
        NestedMessageSource messageSource = SpringContextUtils.getContext().getApplicationContext().getBean(NestedMessageSource.class);
        return this.asResponse(messageSource, args);
    }

    /**
     * 1、根据异常枚举构建接口返回对象
     *
     * @param <T> 接口约定的响应数据类型
     * @param messageSource I18N 国际化资源对象
     * @param args          额外参数
     * @return 接口返回对象
     */
    public <T> R<T> asResponse(NestedMessageSource messageSource, Object... args) {
        String message = messageSource.getMessage(this.getI18nKey(), args, this.getErrorMsg(), LocaleContextHolder.getLocale());
        return new R<>(getCode(), message, null);
    }

    /** {@return 国际化消息键} */
    public String getI18nKey() {
        return i18nKey;
    }

    /** {@return 描述} */
    public String getDesc() {
        return desc;
    }

    /** {@return 业务错误码} */
    public Integer getErrorCode() {
        return errorCode;
    }

    /** {@return 错误描述} */
    public String getErrorMsg() {
        return errorMsg;
    }

    @Override
    public Integer getCode() {
        return errorCode;
    }

    @Override
    public String getReason() {
        return errorMsg;
    }


}
