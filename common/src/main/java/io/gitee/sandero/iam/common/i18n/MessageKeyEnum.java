// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.i18n;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * <p>
 * description
 * </p>
 *
 * @author sander 2024/06/28
 */
@Getter
@RequiredArgsConstructor
public enum MessageKeyEnum {

    MISSING_REQUEST_PARAMETERS("missing.request.parameters"),
    MESSAGE_NOT_READABLE("message.not.readable"),
    METHOD_ARGUMENT_NOT_VALID("method.argument.not.valid"),
    PARAM_BIND_EXCEPTION("param.bind.error"),
    CONSTRAINT_VIOLATION_EXCEPTION("constraint.violation.error"),
    VALIDATION_EXCEPTION("validation.exception"),
    NOT_FOUND_EXCEPTION("not.found.exception"),
    METHOD_NOT_ALLOWED("method.not.allowed"),
    MEDIA_TYPE_NOT_SUPPORTED("media.type.not.supported"),
    INTERNAL_SERVER_ERROR("internal.server.error"),;

    private final String messageKey;

}
