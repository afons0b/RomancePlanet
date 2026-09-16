package romance.planet.project.api.error;

import java.util.Map;
import java.util.TreeMap;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import romance.planet.project.auth.exception.EmailAlreadyRegisteredException;
import romance.planet.project.auth.exception.InvalidRegistrationException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler({BadCredentialsException.class, AccountStatusException.class})
    public ProblemDetail invalidCredentials(Exception exception) {
        return problem(HttpStatus.UNAUTHORIZED, "Credenciais inválidas");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException exception) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Campos inválidos");
        Map<String, String> errors = new TreeMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail malformedJson(HttpMessageNotReadableException exception) {
        return problem(HttpStatus.BAD_REQUEST, "JSON inválido");
    }

    @ExceptionHandler(InvalidRegistrationException.class)
    public ProblemDetail invalidRegistration(InvalidRegistrationException exception) {
        return problem(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ProblemDetail duplicateEmail(EmailAlreadyRegisteredException exception) {
        return problem(HttpStatus.CONFLICT, "E-mail já cadastrado");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integrityViolation(DataIntegrityViolationException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException constraint
                    && "23505".equals(constraint.getSQLState())
                    && "uq_users_email".equals(constraint.getConstraintName())) {
                return problem(HttpStatus.CONFLICT, "E-mail já cadastrado");
            }
        }
        return unexpected(exception);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail unexpected(Exception exception) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno do servidor");
    }

    private ProblemDetail problem(HttpStatus status, String detail) {
        return new ApiProblemDetail(status, detail);
    }
}
