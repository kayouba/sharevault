package pro.kayouba.sharevault.web.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import pro.kayouba.sharevault.service.EmailAlreadyUsedException;
import pro.kayouba.sharevault.service.InvalidFileException;
import pro.kayouba.sharevault.service.InvalidLinkSettingsException;
import pro.kayouba.sharevault.service.LinkStateConflictException;
import pro.kayouba.sharevault.service.ResourceForbiddenException;
import pro.kayouba.sharevault.service.ResourceNotFoundException;

/**
 * Traduit les exceptions en réponses RFC 7807, sans jamais exposer de détail interne.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(EmailAlreadyUsedException.class)
    public ProblemDetail handleEmailAlreadyUsed(EmailAlreadyUsedException e) {
        return problem(HttpStatus.CONFLICT, "Adresse email déjà utilisée");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleIntegrityViolation(DataIntegrityViolationException e) {
        return problem(HttpStatus.CONFLICT, "La ressource est en conflit avec l'état actuel");
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(BadCredentialsException e) {
        return problem(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Ressource introuvable");
    }

    @ExceptionHandler(ResourceForbiddenException.class)
    public ProblemDetail handleForbidden(ResourceForbiddenException e) {
        return problem(HttpStatus.FORBIDDEN, "Accès refusé à cette ressource");
    }

    @ExceptionHandler(InvalidFileException.class)
    public ProblemDetail handleInvalidFile(InvalidFileException e) {
        return problem(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(InvalidLinkSettingsException.class)
    public ProblemDetail handleInvalidLinkSettings(InvalidLinkSettingsException e) {
        return problem(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(LinkStateConflictException.class)
    public ProblemDetail handleLinkStateConflict(LinkStateConflictException e) {
        return problem(HttpStatus.CONFLICT, e.getMessage());
    }

    /**
     * NOT_FOUND, REVOKED et EXPIRED produisent exactement la même réponse : un attaquant qui teste des tokens
     * ne doit pas pouvoir distinguer un lien inexistant d'un lien révoqué ou expiré.
     */
    @ExceptionHandler(PublicAccessDeniedException.class)
    public ProblemDetail handlePublicAccessDenied(PublicAccessDeniedException e) {
        return switch (e.getOutcome()) {
            case QUOTA_EXCEEDED -> problem(HttpStatus.GONE, "Ce lien a atteint son nombre maximal de consultations");
            case BAD_PASSWORD -> problem(HttpStatus.UNAUTHORIZED, "Mot de passe requis ou incorrect");
            case NOT_FOUND, REVOKED, EXPIRED, GRANTED -> problem(HttpStatus.NOT_FOUND, "Lien introuvable");
        };
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest()
                .body(problem(HttpStatus.BAD_REQUEST, "Le fichier dépasse la taille maximale autorisée"));
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception e) {
        LOG.error("Erreur non gérée", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "Requête invalide");
        body.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(body);
    }

    private static ProblemDetail problem(HttpStatus status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }
}
