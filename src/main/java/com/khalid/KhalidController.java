package com.khalid;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/khalid")
public class KhalidController {

    @GetMapping("/hello")
    public String getMethodName() {
        return new String("hello world");
    }

}
