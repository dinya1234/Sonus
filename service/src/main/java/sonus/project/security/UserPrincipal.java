package sonus.project.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record UserPrincipal(
        UUID id,
        String email,
        boolean admin,
        boolean manager
) {

    public List<GrantedAuthority> authorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (admin) {
            authorities.add(new SimpleGrantedAuthority("ADMIN"));
        }
        if (manager) {
            authorities.add(new SimpleGrantedAuthority("MANAGER"));
        }
        return List.copyOf(authorities);
    }
}
