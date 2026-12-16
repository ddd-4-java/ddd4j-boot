/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.boot.sample.exception;

import io.ddd4j.web.webmvc.exception.BaseExceptionHandler;
import org.springframework.web.bind.annotation.ControllerAdvice;

/** 业务异常处理器。 */
@ControllerAdvice
public class BizExceptionHandler extends BaseExceptionHandler {

}