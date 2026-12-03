package com.calmaspace.gestionsalles.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import tools.jackson.databind.exc.MismatchedInputException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> fields.put(error.getField(), error.getDefaultMessage()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "Validation echouee");
        body.put("fields", fields);
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * JSON illisible ou valeur au mauvais format (ex. "nombrePersonnes": 2.5 alors qu'un entier
     * est attendu, US5.4 CA3). On renvoie un 400 avec le champ fautif, au même format que les
     * erreurs de validation, pour que le formulaire puisse afficher le message.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleMessageNotReadable(HttpMessageNotReadableException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "Requête invalide : un ou plusieurs champs ont un format incorrect.");

        if (ex.getMostSpecificCause() instanceof MismatchedInputException mismatch && !mismatch.getPath().isEmpty()) {
            // Le dernier élément du chemin est le nom du champ JSON concerné
            String champ = mismatch.getPath().get(mismatch.getPath().size() - 1).getPropertyName();
            if (champ != null) {
                String message = "nombrePersonnes".equals(champ)
                        ? "Le nombre de participants doit être un entier supérieur ou égal à 1."
                        : "Format invalide pour ce champ.";
                body.put("fields", Map.of(champ, message));
            }
        }
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(EmailAlreadyUsedException.class)
    public ResponseEntity<Map<String, String>> handleEmailUsed(EmailAlreadyUsedException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler({BadCredentialsException.class, UsernameNotFoundException.class, AuthenticationException.class})
    public ResponseEntity<Map<String, String>> handleAuthenticationFailure(Exception ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Email ou mot de passe incorrect"));
    }

    @ExceptionHandler(SalleIntrouvableException.class)
    public ResponseEntity<Map<String, String>> handleSalleIntrouvable(SalleIntrouvableException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(TarifIntrouvableException.class)
    public ResponseEntity<Map<String, String>> handleTarifIntrouvable(TarifIntrouvableException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(NomSalleDejaUtiliseException.class)
    public ResponseEntity<Map<String, String>> handleNomSalleDejaUtilise(NomSalleDejaUtiliseException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(CreneauIndisponibleException.class)
    public ResponseEntity<Map<String, String>> handleCreneauIndisponible(CreneauIndisponibleException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(MotDePasseIncorrectException.class)
    public ResponseEntity<Map<String, String>> handleMotDePasseIncorrect(MotDePasseIncorrectException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, String>> handleInvalidQueryParam(Exception ex) {
        return ResponseEntity.badRequest().body(Map.of("error", "Paramètres de recherche invalides"));
    }
}
