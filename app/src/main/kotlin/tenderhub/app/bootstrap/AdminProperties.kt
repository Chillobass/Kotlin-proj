package tenderhub.app.bootstrap

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AdminProperties::class)
class AdminBootstrapConfig

@ConfigurationProperties("tenderhub.admin")
data class AdminProperties(
    val email: String = "",
    val password: String = "",
    val displayName: String = "Administrator",
)
