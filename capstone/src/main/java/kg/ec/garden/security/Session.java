package kg.ec.garden.security;

/**
 * Who is logged in. It lives only in memory and is dropped on logout.
 */
public record Session(int userId, String username) {
}
