// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam;

import io.gitee.sandero.iam.common.base.MapperScanPackage;
import org.mybatis.spring.annotation.MapperScan;
import io.gitee.sandero.sso.api.KissoClient;
import io.gitee.sandero.sso.api.KissoTokenClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableFeignClients(clients = {KissoClient.class, KissoTokenClient.class})
@EnableScheduling
@EnableDiscoveryClient
@SpringBootApplication
@MapperScan(MapperScanPackage.REPOSITORY)
public class AmApplication {

    public static void main(String[] args) {
        SpringApplication.run(AmApplication.class, args);
    }

}