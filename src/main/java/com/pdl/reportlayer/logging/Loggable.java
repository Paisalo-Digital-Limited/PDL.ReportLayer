package com.pdl.reportlayer.logging;

import java.lang.annotation.*;

@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Loggable {
    
    LogLevel level() default LogLevel.INFO;
    
    boolean logArgs() default true;
    
    boolean logResult() default true;
    
    boolean logExecutionTime() default true;
    
    String[] excludeArgs() default {};
    
    enum LogLevel {
        TRACE, DEBUG, INFO, WARN, ERROR
    }
}