package hn.terapia.security;

import org.mindrot.jbcrypt.BCrypt;
import java.util.Set;

/**
 * Validacion de contraseñas bajo estandares de Hardening (OWASP ASVS).
 */
public class PasswordValidator {

    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "password123!", "admin123456!", "qwerty123456!", "123456789012"
    );

    public static String validate(String password, int minLength, boolean reqUpper,
                                  boolean reqLower, boolean reqDigit, boolean reqSpecial) {
        if (password == null || password.length() < minLength) {
            return "La contraseña debe tener al menos " + minLength + " caracteres.";
        }
        if (password.contains(" ")) {
            return "La contraseña no puede contener espacios en blanco.";
        }
        if (reqUpper && !password.matches(".*[A-Z].*")) {
            return "Debe incluir al menos una letra mayuscula.";
        }
        if (reqLower && !password.matches(".*[a-z].*")) {
            return "Debe incluir al menos una letra minuscula.";
        }
        if (reqDigit && !password.matches(".*[0-9].*")) {
            return "Debe incluir al menos un numero.";
        }
        if (reqSpecial && !password.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?].*")) {
            return "Debe incluir al menos un caracter especial (ej. !@#$%).";
        }
        if (COMMON_PASSWORDS.contains(password.toLowerCase())) {
            return "La contraseña es demasiado comun. Elija una mas segura.";
        }
        return null; // Valida
    }

    public static String hash(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(12));
    }

    public static boolean verify(String plainPassword, String hashed) {
        if (plainPassword == null || hashed == null) return false;
        try {
            return BCrypt.checkpw(plainPassword, hashed);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
