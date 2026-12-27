package tenderhub.app.bootstrap

import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component
import tenderhub.users.application.UserService

@Component
class AdminBootstrap(
    private val properties: AdminProperties,
    private val userService: UserService,
) : ApplicationRunner {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun run(args: ApplicationArguments) {
        if (properties.email.isBlank() || properties.password.isBlank()) {
            log.warn("tenderhub.admin.email/password are not set: no bootstrap administrator will be created")
            return
        }
        val admin = userService.ensureAdmin(properties.email, properties.password, properties.displayName)
        log.info("Bootstrap administrator is available: {}", admin.email)
    }
}
