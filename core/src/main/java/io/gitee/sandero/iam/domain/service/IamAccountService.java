// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamAccount;
import io.gitee.sandero.iam.common.entity.IamUser;

import java.time.LocalDate;
import java.util.Map;

/**
 * 账号域服务（iam_account）。
 */
public interface IamAccountService extends IService<IamAccount> {

    /**
     * 校验平台内账号密码；成功返回 accountId，失败返回 0。
     */
    Long verifyCredentials(Long platformId, String accountName, String password);

    /**
     * 应用层契约（§6.3）：platformCode + account + password → userId（跨 accountId 域转换）。
     */
    Long verifyCredentialsByCode(String platformCode, String account, String password);

    /**
     * 账号 → 全局用户档案。
     */
    IamUser getAccountUser(Long accountId);

    /**
     * 自助注册（事务：iam_user + iam_account + iam_platform_user + 默认角色，任一步失败整体回滚）。
     * mobile / email 至少填一个，两者都空则拒绝。
     */
    IamAccount register(String platformCode, String username, String password, String mobile, String email);

    /**
     * 重置密码（弱校验）：platformCode + username 定位账号，手机号/邮箱任一匹配后更新密码。
     * 失败统一抛 BusinessException("账号信息校验失败")，不区分账号是否存在。
     */
    void resetPassword(String platformCode, String username, String mobile, String email, String newPassword);

    /** 指定日期新增用户数（iam_account.create_time 落在当日，按 user_id 去重）；platformId=null 表示全平台。 */
    long countNewUsers(Long platformId, LocalDate date);

    /** 区间内每日新增用户数（按 user_id 去重），无数据的日期补 0。 */
    Map<LocalDate, Long> countNewUsersByDate(Long platformId, LocalDate from, LocalDate to);
}