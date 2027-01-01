// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * <p>
 * description
 * </p>
 *
 * @author sander 2024/06/27
 */
@Slf4j
@Component
public class SpringContextUtil implements ApplicationContextAware {

    private static volatile ApplicationContext context = null;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        if (applicationContext == null) {
            throw new IllegalArgumentException("applicationContext 不能为 null");
        }
        context = applicationContext;
    }


    // 传入线程中
    public static <T> T getBean(String beanName) {
        return (T) context.getBean(beanName);
    }

    public static <T> T getBean(String beanName, Class<T> clazz) {
        return context.getBean(beanName, clazz);
    }

    public static <T> T getBean(Class<T> clazz) {
        return context.getBean(clazz);
    }

    /**
     * 国际化使用
     *
     * @param key 国家
     * @return String
     */
    public static String getMessage(String key) {
        log.warn("SpringContextUtil.getMsg: {}", key);
        return context.getMessage(key, null, Locale.getDefault());
    }


    /**
     * 获取当前环境
     *
     * @return String
     */
    public static String getActiveProfile() {
        for (String active : context.getEnvironment().getActiveProfiles()) {
            return active;
        }
        return null;
    }

}
