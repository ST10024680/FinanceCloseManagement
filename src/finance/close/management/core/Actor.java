package finance.close.management.core;
import java.util.Set;
public final class Actor {
  private final String username;
  private final Set<String> roles;
  public Actor(String username, Set<String> roles) { this.username=username; this.roles=roles; }
  public String getUsername() { return username; }
  public boolean has(String role) { return roles.contains(role); }
  public void require(String... allowed) {
    for(String role:allowed) if(has(role)) return;
    throw new IllegalArgumentException("You do not have permission for this action.");
  }
}
