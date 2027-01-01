// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.NullValue;
import net.sf.jsqlparser.schema.Column;
import io.gitee.sandero.iam.infrastructure.context.PlatformContext;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Set;

/**
 * MyBatis-Plus 插件配置：多租户(平台)隔离 + 分页 + 乐观锁。
 * 依据 docs/iam-refactor.md §4.3。
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * 全局表（无 platform_id，永不过滤）。
     */
    private static final Set<String> GLOBAL_TABLES =
        Set.of("iam_user", "iam_platform", "stat_event_dedup", "stat_platform_daily");

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 多租户(平台)隔离 —— 置于分页之前，保证 count/分页也带 platform_id
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                Long pid = PlatformContextHolder.platformId();
                return pid == null ? new NullValue() : new LongValue(pid);
            }

            @Override
            public String getTenantIdColumn() {
                return "platform_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                if (GLOBAL_TABLES.contains(tableName)) {
                    return true; // 全局表永远不过滤
                }
                PlatformContext ctx = PlatformContextHolder.get();
                // 无平台上下文（登录/注册/SSO BFF/内部接口等白名单引导期请求）：不过滤。
                // 注意：不能只判断 isAllPlatform()——CTX==null 时它会返回 false，
                // 从而注入 `platform_id IS NULL`，导致 MP 默认 getById/list 等查询静默查不到数据。
                // 有上下文的普通业务请求仍按 platform_id 严格隔离。
                return ctx == null || ctx.getPlatformId() == null;
            }

            @Override
            public boolean ignoreInsert(List<Column> columns, String tenantIdColumn) {
                // 若 INSERT 已显式携带 platform_id（注册等引导期写入），尊重显式值；
                // 否则由拦截器从上下文注入（防止普通请求跨平台写）。
                return columns.stream()
                        .map(Column::getColumnName)
                        .anyMatch(i -> i.equalsIgnoreCase(tenantIdColumn));
            }
        }));
        // 分页插件
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        // 乐观锁插件
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }
}
