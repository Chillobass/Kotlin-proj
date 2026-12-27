package tenderhub.app.security

import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import tenderhub.common.Actor
import tenderhub.common.Role
import java.util.UUID

class AuthenticatedUser(
    val id: UUID,
    private val email: String,
    private val passwordHash: String,
    val role: Role,
    val blocked: Boolean,
) : UserDetails {
    fun toActor() = Actor(id, role, blocked)

    override fun getAuthorities(): MutableCollection<out GrantedAuthority> = mutableListOf(SimpleGrantedAuthority("ROLE_${role.name}"))

    override fun getPassword(): String = passwordHash

    override fun getUsername(): String = email

    override fun isAccountNonExpired() = true

    override fun isAccountNonLocked() = true

    override fun isCredentialsNonExpired() = true

    override fun isEnabled() = true
}
