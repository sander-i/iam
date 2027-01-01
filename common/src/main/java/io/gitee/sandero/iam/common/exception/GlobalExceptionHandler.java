// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.exception;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.tools.bedrock.exception.BusinessException;
import org.tools.bedrock.http.resp.R;
import org.tools.bedrock.http.resp.RR;
import org.tools.bedrock.util.BaseUtils;

import java.util.Objects;
import java.util.Set;

/**
 * @author sander
 * @date 2024/12/07
 **/
@Slf4j
//@RestControllerAdvice
//@Order(0)
public class GlobalExceptionHandler {

    /**
     * 缺少请求参数
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public RR handleMissingServletRequestParameterException(MissingServletRequestParameterException e) {
        log.error("缺少请求参数：", e);
        return R.fail(e.getMessage());
    }

    /**
     * 参数解析错误
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public RR handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        log.error("参数解析失败：", e);
        return R.fail(e.getMessage());
    }

    /**
     * 参数验证失败
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public RR handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        BindingResult result = e.getBindingResult();
        FieldError error = result.getFieldError();
        String field = Objects.requireNonNull(error).getField();
        String code = error.getDefaultMessage();
        String message = String.format("%s:%s", field, code);
        log.error("参数验证失败:" + message, e);
        return R.fail(e.getMessage());
    }

    /**
     * 参数绑定异常
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(BindException.class)
    public RR handleBindException(BindException e) {
        BindingResult result = e.getBindingResult();
        FieldError error = result.getFieldError();
        String field = Objects.requireNonNull(error).getField();
        String code = error.getDefaultMessage();
        String message = String.format("%s:%s", field, code);
        log.error("参数绑定异常:" + message, e);
        return R.fail(e.getMessage());
    }


    /**
     * 约束冲突异常
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(ConstraintViolationException.class)
    public RR handleConstraintViolationException(ConstraintViolationException e) {
        Set<ConstraintViolation<?>> violations = e.getConstraintViolations();
        ConstraintViolation<?> violation = violations.iterator().next();
        String message = violation.getMessage();
        log.error("参数约束冲突异常：" + message, e);
        return R.fail(e.getMessage());
    }

    /**
     * 参数验证异常
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(ValidationException.class)
    public RR handleValidationException(ValidationException e) {
        log.error("参数验证失败:", e);
        return R.fail(e.getMessage());
    }

    /**
     * 请求未找到
     */
    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(NoHandlerFoundException.class)
    public RR noHandlerFoundException(NoHandlerFoundException e) {
        log.error("未找到请求:", e);
        return R.fail(e.getMessage());
    }


    /**
     * 不支持请求方法
     */
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public RR handleHttpRequestMethodNotSupportedException(HttpServletRequest request, HttpRequestMethodNotSupportedException e) {
        String url = request != null ? request.getRequestURL().toString() : null;
        log.error("不支持请求方法,url:{},method:{},仅支持:{}", url, e.getMethod(), e.getSupportedHttpMethods());
        return R.fail(e.getMessage());
    }

    /**
     * 415 不支持的媒体类型
     */
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public RR handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException e) {
        log.error("不支持媒体类型:", e);
        return R.fail(e.getMessage());
    }

    /**
     * 业务层需要自己声明异常的情况
     */
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(BusinessException.class)
    public RR handleServiceException(BusinessException e) {
        if (BaseUtils.isEmpty(e.getMessage())) {
            // 当异常信息为空时，打印异常堆栈信息
            log.info("BusinessException异常统一拦截:{}", e.getMessage(), e);
        } else {
            log.info("BusinessException异常统一拦截:{}", e.getMessage());
        }
        return R.fail(e.getMessage());
    }

    /**
     * 处理参数异常，参数异常需要声明的异常情况
     *
     * @param e 异常
     * @return {@link R}<{@link Void}>
     */
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(IllegalArgumentException.class)
    public RR handleArgumentException(IllegalArgumentException e) {
        log.error("参数异常:", e);
        return R.fail(e.getMessage());
    }

    /**
     * 内部服务器异常
     */
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(value = Exception.class)
    public RR defaultErrorHandler(Exception e) {
        log.error("内部服务器错误:", e);
        return R.fail(e.getMessage());
    }

}
