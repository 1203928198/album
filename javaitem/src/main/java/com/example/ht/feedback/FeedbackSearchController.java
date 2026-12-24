package com.example.ht.feedback;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/user/search")
public class FeedbackSearchController {
    private final FeedbackSearchData data;
    @PostMapping("/code") public Result<String> code() {return Result.success(data.reserveCode(user()));}
    @GetMapping("/history") public Result<List<String>> history() {return Result.success(data.history(user()));}
    @PostMapping("/history") public Result<List<String>> remember(@RequestBody Map<String,String> body) {return Result.success(data.remember(user(),body.get("keyword")));}
    @PostMapping("/history/remove") public Result<List<String>> remove(@RequestBody Map<String,String> body) {return Result.success(data.removeHistory(user(),body.get("keyword"),false));}
    @PostMapping("/history/clear") public Result<List<String>> clear() {return Result.success(data.removeHistory(user(),null,true));}
    @GetMapping("/related") public Result<Map<String,Object>> related(@RequestParam String kind,@RequestParam String keyword,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size) {return Result.success(data.related(user(),kind,keyword,page,size));}
    private Long user() {return SecurityUserUtil.currentUserIdOrNull();}
}
