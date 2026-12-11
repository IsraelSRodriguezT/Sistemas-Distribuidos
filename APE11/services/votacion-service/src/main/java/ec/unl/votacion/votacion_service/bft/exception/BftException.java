package ec.unl.votacion.votacion_service.bft.exception;

import org.springframework.http.HttpStatus;

public class BftException extends RuntimeException {

    private final HttpStatus status;

    public BftException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
