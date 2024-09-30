package com.example.integrationhub.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import org.springframework.web.servlet.HandlerInterceptor
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse

@Configuration
class SecurityConfig(
    @Value("\${hub.security.token:secret-hub-token-2024}") private val hubToken: String
) : WebMvcConfigurer {

    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(AdminTokenInterceptor(hubToken))
            .addPathPatterns("/api/v1/admin/**")
    }
}

class AdminTokenInterceptor(private val expectedToken: String) : HandlerInterceptor {
    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        val token = request.getHeader("X-Hub-Token")
        if (token != expectedToken) {
            response.status = HttpServletResponse.SC_UNAUTHORIZED
            response.contentType = "application/json"
            response.writer.write("""{"status":"UNAUTHORIZED","message":"Invalid or missing X-Hub-Token"}""")
            return false
        }
        return true
    }
}
