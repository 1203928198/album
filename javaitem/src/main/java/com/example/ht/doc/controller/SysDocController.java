package com.example.ht.doc.controller;

import com.example.ht.common.Result;
import com.example.ht.doc.service.SysDocService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/doc")
public class SysDocController {

    private final SysDocService sysDocService;

    public SysDocController(SysDocService sysDocService) {
        this.sysDocService = sysDocService;
    }

    @GetMapping("/resolve")
    public Result<Map<Long, String>> resolve(@RequestParam(required = false) List<Long> ids) {
        if (ids == null) {
            ids = new ArrayList<>();
        }
        return Result.success(sysDocService.resolveAccessUrlByIds(ids));
    }
}
