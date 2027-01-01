// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.common.entity.AuthLoginLog;
import io.gitee.sandero.iam.common.entity.IamAuthChangeLog;
import io.gitee.sandero.iam.common.entity.IamOperLog;
import io.gitee.sandero.iam.common.vo.PageResult;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import io.gitee.sandero.iam.infrastructure.repository.AuthLoginLogMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamAuthChangeLogMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamOperLogMapper;
import io.gitee.sandero.iam.infrastructure.util.CsvUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

/**
 * 审计中心接口（§1 审计中心：登录日志 / 操作日志 / 授权变更日志）。
 * 端点路径与 init-data.sql 中 API 资源（api:audit:*）一致。
 */
@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuthLoginLogMapper authLoginLogMapper;
    private final IamOperLogMapper iamOperLogMapper;
    private final IamAuthChangeLogMapper iamAuthChangeLogMapper;

    @GetMapping("/login")
    @RequiresPermission("audit:login:list")
    public R<PageResult<AuthLoginLog>> loginLogs(@RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long size) {
        Page<AuthLoginLog> p = authLoginLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<AuthLoginLog>().orderByDesc(AuthLoginLog::getLoginTime));
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    @GetMapping("/oper")
    @RequiresPermission("audit:oper:list")
    public R<PageResult<IamOperLog>> operLogs(@RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "20") long size) {
        Page<IamOperLog> p = iamOperLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<IamOperLog>().orderByDesc(IamOperLog::getOperTime));
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    @GetMapping("/change")
    @RequiresPermission("audit:change:list")
    public R<PageResult<IamAuthChangeLog>> changeLogs(@RequestParam(defaultValue = "1") long page,
                                                      @RequestParam(defaultValue = "20") long size) {
        Page<IamAuthChangeLog> p = iamAuthChangeLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<IamAuthChangeLog>().orderByDesc(IamAuthChangeLog::getCreateTime));
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    /** 登录日志导出（CSV，UTF-8 BOM 便于 Excel 直接打开）。 */
    @GetMapping("/login/export")
    @RequiresPermission("audit:login:export")
    public ResponseEntity<byte[]> exportLogin(@RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10000") long size) {
        Page<AuthLoginLog> p = authLoginLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<AuthLoginLog>().orderByDesc(AuthLoginLog::getLoginTime));
        StringBuilder sb = new StringBuilder();
        sb.append("ID,用户ID,登录方式,结果,失败原因,IP,设备,登录时间\n");
        for (AuthLoginLog l : p.getRecords()) {
            sb.append(CsvUtil.cell(l.getId())).append(',')
              .append(CsvUtil.cell(l.getUserId())).append(',')
              .append(CsvUtil.cell(loginTypeText(l.getLoginType()))).append(',')
              .append(CsvUtil.cell(l.getResult() != null && l.getResult() == 1 ? "成功" : "失败")).append(',')
              .append(CsvUtil.cell(l.getFailReason())).append(',')
              .append(CsvUtil.cell(l.getIp())).append(',')
              .append(CsvUtil.cell(l.getDevice())).append(',')
              .append(CsvUtil.cell(l.getLoginTime())).append('\n');
        }
        return CsvUtil.file("login-log.csv", sb.toString());
    }

    /** 操作日志导出（CSV）。 */
    @GetMapping("/oper/export")
    @RequiresPermission("audit:oper:export")
    public ResponseEntity<byte[]> exportOper(@RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10000") long size) {
        Page<IamOperLog> p = iamOperLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<IamOperLog>().orderByDesc(IamOperLog::getOperTime));
        StringBuilder sb = new StringBuilder();
        sb.append("ID,用户ID,模块,动作,方法,路径,结果,耗时(ms),IP,操作时间\n");
        for (IamOperLog l : p.getRecords()) {
            sb.append(CsvUtil.cell(l.getId())).append(',')
              .append(CsvUtil.cell(l.getUserId())).append(',')
              .append(CsvUtil.cell(l.getModule())).append(',')
              .append(CsvUtil.cell(l.getAction())).append(',')
              .append(CsvUtil.cell(l.getMethod())).append(',')
              .append(CsvUtil.cell(l.getPath())).append(',')
              .append(CsvUtil.cell(l.getResult() != null && l.getResult() == 1 ? "成功" : "失败")).append(',')
              .append(CsvUtil.cell(l.getCostMs())).append(',')
              .append(CsvUtil.cell(l.getIp())).append(',')
              .append(CsvUtil.cell(l.getOperTime())).append('\n');
        }
        return CsvUtil.file("oper-log.csv", sb.toString());
    }

    /** 授权变更日志导出（CSV）。 */
    @GetMapping("/change/export")
    @RequiresPermission("audit:change:export")
    public ResponseEntity<byte[]> exportChange(@RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10000") long size) {
        Page<IamAuthChangeLog> p = iamAuthChangeLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<IamAuthChangeLog>().orderByDesc(IamAuthChangeLog::getCreateTime));
        StringBuilder sb = new StringBuilder();
        sb.append("ID,操作人ID,目标类型,目标ID,变更类型,变更前,变更后,创建时间\n");
        for (IamAuthChangeLog l : p.getRecords()) {
            sb.append(CsvUtil.cell(l.getId())).append(',')
              .append(CsvUtil.cell(l.getOperatorId())).append(',')
              .append(CsvUtil.cell(l.getTargetType())).append(',')
              .append(CsvUtil.cell(l.getTargetId())).append(',')
              .append(CsvUtil.cell(l.getChangeType())).append(',')
              .append(CsvUtil.cell(l.getBeforeJson())).append(',')
              .append(CsvUtil.cell(l.getAfterJson())).append(',')
              .append(CsvUtil.cell(l.getCreateTime())).append('\n');
        }
        return CsvUtil.file("change-log.csv", sb.toString());
    }

    private static String loginTypeText(Integer t) {
        if (t == null) return "";
        return switch (t) {
            case 1 -> "密码";
            case 2 -> "SSO";
            case 3 -> "OAuth";
            case 4 -> "扫码";
            default -> String.valueOf(t);
        };
    }
}
