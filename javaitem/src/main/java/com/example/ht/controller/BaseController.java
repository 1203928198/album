package com.example.ht.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.common.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

public class BaseController<T, IS extends IService<T>> {

    @Autowired
    protected IS service;

    @PostMapping("/page")
    public Result<Page<T>> page(@RequestParam(defaultValue = "1") int pageNo,
                                @RequestParam(defaultValue = "20") int pageSize,
                                    T entity) {
        return Result.success(service.page(new Page<T>(pageNo, pageSize), new LambdaQueryWrapper<>(entity)));
    }

}
