package com.village

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

@SpringBootTest
@ActiveProfiles("test")
class ContextTest {
    @Test
    fun contextLoads() {
        // 验证实体映射与全部 Repository 查询方法能正确解析
    }
}
