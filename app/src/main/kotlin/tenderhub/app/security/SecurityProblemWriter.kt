package tenderhub.app.security

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.stereotype.Component
import java.net.URI

@Component
class SecurityProblemWriter(private val objectMapper: ObjectMapper) :
    AuthenticationEntryPoint,
    AccessDeniedHandler {
    override fun commence(request: HttpServletRequest, response: HttpServletResponse, authException: AuthenticationException) {
        response.setHeader("WWW-Authenticate", "Basic realm=\"tenderhub\"")
        write(response, request, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Требуется аутентификация (HTTP Basic)")
    }

    override fun handle(request: HttpServletRequest, response: HttpServletResponse, accessDeniedException: AccessDeniedException) {
        write(response, request, HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Недостаточно прав")
    }

    private fun write(response: HttpServletResponse, request: HttpServletRequest, status: HttpStatus, code: String, detail: String) {
        val problem = ProblemDetail.forStatusAndDetail(status, detail).apply {
            title = status.reasonPhrase
            instance = URI.create(request.requestURI)
            setProperty("code", code)
        }
        response.status = status.value()
        response.contentType = MediaType.APPLICATION_PROBLEM_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        objectMapper.writeValue(response.outputStream, problem)
    }
}
