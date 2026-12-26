package com.village.common

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice

/** 统一返回体：code=0 成功，非 0 为业务错误码 */
data class R<T>(val code: Int = 0, val msg: String = "ok", val data: T? = null)

fun <T> ok(data: T? = null): R<T> = R(0, "ok", data)
fun fail(code: Int, msg: String): R<Nothing> = R(code, msg, null)

class BizException(val code: Int = 400, override val message: String) : RuntimeException(message)

/** 分页结果 */
data class PageData<T>(val total: Long, val page: Int, val size: Int, val list: List<T>)

@RestControllerAdvice
class GlobalExceptionHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * 业务异常也返回真实 HTTP 状态码（原来一律 200，监控和 nginx 日志都看不出出错）。
     * 响应体仍是 {code,msg,data}，客户端按 httpStatus 或 code 判断都可以。
     */
    @ExceptionHandler(BizException::class)
    fun onBiz(e: BizException): ResponseEntity<R<Nothing>> {
        log.warn("业务异常({}): {}", e.code, e.message)
        val status = when (e.code) {
            400 -> HttpStatus.BAD_REQUEST
            401 -> HttpStatus.UNAUTHORIZED
            403 -> HttpStatus.FORBIDDEN
            404 -> HttpStatus.NOT_FOUND
            409 -> HttpStatus.CONFLICT
            410 -> HttpStatus.GONE
            413 -> HttpStatus.PAYLOAD_TOO_LARGE
            429 -> HttpStatus.TOO_MANY_REQUESTS
            else -> HttpStatus.BAD_REQUEST
        }
        return ResponseEntity.status(status).body(fail(e.code, e.message))
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun onValid(e: MethodArgumentNotValidException): ResponseEntity<R<Nothing>> =
        ResponseEntity.badRequest().body(
            fail(400, e.bindingResult.fieldErrors.firstOrNull()?.defaultMessage ?: "参数不合法")
        )

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException::class)
    fun onTooLarge(e: Exception): ResponseEntity<R<Nothing>> =
        ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(fail(413, "文件超过服务器上限"))

    @ExceptionHandler(Exception::class)
    fun onOther(e: Exception): ResponseEntity<R<Nothing>> {
        log.error("未预期异常", e)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(fail(500, "服务器开小差了，请稍后再试"))
    }
}
