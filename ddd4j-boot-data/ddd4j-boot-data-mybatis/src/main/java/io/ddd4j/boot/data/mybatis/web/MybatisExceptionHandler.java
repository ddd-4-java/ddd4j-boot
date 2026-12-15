/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
package io.ddd4j.boot.data.mybatis.web;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import io.ddd4j.core.api.ApiCode;
import io.ddd4j.core.api.R;
import io.ddd4j.web.webmvc.exception.BaseExceptionHandler;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.binding.BindingException;
import org.apache.ibatis.cache.CacheException;
import org.apache.ibatis.datasource.DataSourceException;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.exceptions.TooManyResultsException;
import org.apache.ibatis.executor.result.ResultMapException;
import org.apache.ibatis.plugin.PluginException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extension.context.NestedMessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * 异常增强，以JSON的形式返回给客服端
 * 异常增强类型：NullPointerException,RunTimeException,ClassCastException,
 * NoSuchMethodException,IOException,IndexOutOfBoundsException
 */
@ControllerAdvice
@ResponseBody
@Slf4j
public class MybatisExceptionHandler extends BaseExceptionHandler {

    private final NestedMessageSource messageSource;

    /**
     * 创建持久化异常处理器。
     *
     * @param messageSource 应用消息源
     */
    @Autowired
    public MybatisExceptionHandler(NestedMessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /**---------------------Mybatis 异常----------------------------*/

    /**
     * 将 MyBatis 异常转换为 HTTP 500 统一响应。
     *
     * @param ex 原始持久化异常
     * @return 包含错误说明的 HTTP 500 响应
     */
    @ExceptionHandler({BindingException.class})
    public ResponseEntity<R<String>> mybatisBindingException(BindingException ex) {
        this.logException(ex);
        R<String> resp = ApiCode.SERVER_ERROR.toResponse("MyBatis:绑定异常");
        return new ResponseEntity<>(resp, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 将 MyBatis 异常转换为 HTTP 500 统一响应。
     *
     * @param ex 原始持久化异常
     * @return 包含错误说明的 HTTP 500 响应
     */
    @ExceptionHandler({CacheException.class})
    public ResponseEntity<R<String>> mybatisCacheException(CacheException ex) {
        this.logException(ex);
        R<String> resp = ApiCode.SERVER_ERROR.toResponse("MyBatis:缓存异常");
        return new ResponseEntity<>(resp, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 将 MyBatis 异常转换为 HTTP 500 统一响应。
     *
     * @param ex 原始持久化异常
     * @return 包含错误说明的 HTTP 500 响应
     */
    @ExceptionHandler({DataSourceException.class})
    public ResponseEntity<R<String>> mybatisDataSourceException(DataSourceException ex) {
        this.logException(ex);
        R<String> resp = ApiCode.SERVER_ERROR.toResponse("MyBatis:数据源异常");
        return new ResponseEntity<>(resp, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 将 MyBatis 异常转换为 HTTP 500 统一响应。
     *
     * @param ex 原始持久化异常
     * @return 包含错误说明的 HTTP 500 响应
     */
    @ExceptionHandler({PluginException.class})
    public ResponseEntity<R<String>> mybatisPluginException(PluginException ex) {
        this.logException(ex);
        R<String> resp = ApiCode.SERVER_ERROR.toResponse("MyBatis:插件异常");
        return new ResponseEntity<>(resp, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 将 MyBatis 异常转换为 HTTP 500 统一响应。
     *
     * @param ex 原始持久化异常
     * @return 包含错误说明的 HTTP 500 响应
     */
    @ExceptionHandler({ResultMapException.class})
    public ResponseEntity<R<String>> mybatisResultMapException(ResultMapException ex) {
        this.logException(ex);
        R<String> resp = ApiCode.SERVER_ERROR.toResponse("MyBatis:结果集异常");
        return new ResponseEntity<>(resp, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 将 MyBatis 异常转换为 HTTP 500 统一响应。
     *
     * @param ex 原始持久化异常
     * @return 包含错误说明的 HTTP 500 响应
     */
    @ExceptionHandler({TooManyResultsException.class})
    public ResponseEntity<R<String>> mybatisTooManyResultsException(TooManyResultsException ex) {
        this.logException(ex);
        R<String> resp = ApiCode.SERVER_ERROR.toResponse("MyBatis:结果集异常,返回了多条数据");
        return new ResponseEntity<>(resp, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 将 MyBatis 异常转换为 HTTP 500 统一响应。
     *
     * @param ex 原始持久化异常
     * @return 包含错误说明的 HTTP 500 响应
     */
    @ExceptionHandler({PersistenceException.class})
    public ResponseEntity<R<String>> mybatisPersistenceException(PersistenceException ex) {
        this.logException(ex);
        R<String> resp = ApiCode.SERVER_ERROR.toResponse("MyBatis 内部异常：" + ex.getMessage());
        return new ResponseEntity<>(resp, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 将 MyBatis 异常转换为 HTTP 500 统一响应。
     *
     * @param ex 原始持久化异常
     * @return 包含错误说明的 HTTP 500 响应
     */
    @ExceptionHandler({MybatisPlusException.class})
    public ResponseEntity<R<String>> mybatisPlusException(MybatisPlusException ex) {
        this.logException(ex);
        R<String> resp = ApiCode.SERVER_ERROR.toResponse("MyBatis Plus 异常：" + ex.getMessage());
        return new ResponseEntity<>(resp, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 返回异常处理使用的消息源。
     *
     * @return 注入的国际化消息源
     */
    public NestedMessageSource getMessageSource() {
        return messageSource;
    }

}
