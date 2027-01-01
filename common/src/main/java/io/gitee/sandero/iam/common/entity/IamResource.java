// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * iam_resource
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_resource")
public class IamResource extends IamBaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 所属平台
     */
    private Long platformId;

    /**
     * 父资源id,0为根
     */
    private Long parentId;

    /**
     * 资源名
     */
    private String name;

    /**
     * 1=目录 2=菜单 3=按钮 4=API 5=数据权限
     */
    private Integer type;

    /**
     * 资源标识/权限点
     */
    private String code;

    /**
     * 前端路由
     */
    private String path;

    /**
     * 前端组件
     */
    private String component;

    /**
     * type=4: GET/POST/PUT/DELETE
     */
    private String apiMethod;

    /**
     * type=4: 接口路径/正则
     */
    private String apiPath;

    /**
     * 图标
     */
    private String icon;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 是否可见
     */
    private Integer visible;

    /**
     * 状态
     */
    private Integer status;
}
