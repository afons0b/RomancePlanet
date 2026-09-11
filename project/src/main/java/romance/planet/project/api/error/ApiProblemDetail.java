package romance.planet.project.api.error;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** Problem response that omits the request URI from its JSON representation. */
public class ApiProblemDetail extends ProblemDetail {
    public ApiProblemDetail(HttpStatus status, String detail) {
        super(status.value());
        setDetail(detail);
    }

    @Override
    @JsonIgnore
    public URI getInstance() {
        return super.getInstance();
    }
}
