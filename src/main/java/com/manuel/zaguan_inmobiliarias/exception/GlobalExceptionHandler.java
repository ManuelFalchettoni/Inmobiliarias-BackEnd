package com.manuel.zaguan_inmobiliarias.exception;

import com.manuel.zaguan_inmobiliarias.dto.response.error.ApiErrorResponse;
import com.manuel.zaguan_inmobiliarias.exception.agency.AgencyAlreadyExistsException;
import com.manuel.zaguan_inmobiliarias.exception.auth.ForbiddenActionException;
import com.manuel.zaguan_inmobiliarias.exception.auth.InvalidCredentialsException;
import com.manuel.zaguan_inmobiliarias.exception.auth.InvalidPasswordResetTokenException;
import com.manuel.zaguan_inmobiliarias.exception.agency.AgencyNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.agency.AgencyPendingVerificationException;
import com.manuel.zaguan_inmobiliarias.exception.agency.AgencySignupNotSentException;
import com.manuel.zaguan_inmobiliarias.exception.agency.InvalidAgencyCodeException;
import com.manuel.zaguan_inmobiliarias.exception.contractparty.ContractPartyNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.contractparty.ContractPartyNotOwnerException;
import com.manuel.zaguan_inmobiliarias.exception.crm.CrmAlertNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.crm.CrmHistoryNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.crm.CrmPropertyNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.crm.OfferNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.people.PeopleNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.property.InvalidSearchFilterException;
import com.manuel.zaguan_inmobiliarias.exception.property.PropertyAgencyMismatchException;
import com.manuel.zaguan_inmobiliarias.exception.property.PropertyHasActiveContractsException;
import com.manuel.zaguan_inmobiliarias.exception.property.PropertyHasOpenLeadsException;
import com.manuel.zaguan_inmobiliarias.exception.property.PropertyNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.property.contract.PropertyContractNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.property.contract.PropertyContractOverlapException;
import com.manuel.zaguan_inmobiliarias.exception.property.owner.PropertyOwnerAlreadyExistsException;
import com.manuel.zaguan_inmobiliarias.exception.property.owner.PropertyOwnerNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.property.photo.InvalidPhotoException;
import com.manuel.zaguan_inmobiliarias.exception.property.photo.PhotoLimitExceededException;
import com.manuel.zaguan_inmobiliarias.exception.property.photo.PhotoStorageException;
import com.manuel.zaguan_inmobiliarias.exception.property.photo.PropertyPhotoNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.property.price.PropertyPriceAlreadyExistsException;
import com.manuel.zaguan_inmobiliarias.exception.property.price.PropertyPriceNotFoundException;
import com.manuel.zaguan_inmobiliarias.exception.user.UserAlreadyExistsException;
import com.manuel.zaguan_inmobiliarias.exception.user.UserNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

//Atrapa las excepciones de todos los controllers y las devuelve siempre con el mismo formato
@RestControllerAdvice
public class GlobalExceptionHandler {

    //----------------------Property-------------------------
    @ExceptionHandler(PropertyNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handlePropertyNotFound(PropertyNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(PropertyAgencyMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handlePropertyAgencyMismatch(PropertyAgencyMismatchException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    @ExceptionHandler(PropertyHasActiveContractsException.class)
    public ResponseEntity<ApiErrorResponse> handlePropertyHasActiveContracts(PropertyHasActiveContractsException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    @ExceptionHandler(PropertyHasOpenLeadsException.class)
    public ResponseEntity<ApiErrorResponse> handlePropertyHasOpenLeads(PropertyHasOpenLeadsException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    @ExceptionHandler(InvalidSearchFilterException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidSearchFilter(InvalidSearchFilterException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }
    //------------------Password (usuarios e inmobiliarias)-------------
    //400 y no 401: no hay login ni sesion, es un dato del body que no coincide
    @ExceptionHandler(InvalidCurrentPasswordException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCurrentPassword(InvalidCurrentPasswordException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    //-------------------------------Auth-------------------------------
    //401: el login fallo. El mensaje no dice si fue el email o la contraseña
    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(InvalidCredentialsException e, HttpServletRequest request){
        return build(HttpStatus.UNAUTHORIZED, e.getMessage(), request);
    }

    //400: el link de recuperacion no existe, ya se uso o vencio
    @ExceptionHandler(InvalidPasswordResetTokenException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidPasswordResetToken(InvalidPasswordResetTokenException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    @ExceptionHandler(ForbiddenActionException.class)
    public ResponseEntity<ApiErrorResponse> handleForbiddenAction(ForbiddenActionException e, HttpServletRequest request){
        return build(HttpStatus.FORBIDDEN, e.getMessage(), request);
    }

    //---------------------PropertyPhoto----------------------------
    @ExceptionHandler(PropertyPhotoNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handlePhotoNotFound(PropertyPhotoNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(InvalidPhotoException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidPhoto(InvalidPhotoException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    @ExceptionHandler(PhotoLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handlePhotoLimit(PhotoLimitExceededException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    //Falla de MinIO (caido, sin permisos, etc.).
    @ExceptionHandler(PhotoStorageException.class)
    public ResponseEntity<ApiErrorResponse> handlePhotoStorage(PhotoStorageException e, HttpServletRequest request){
        return build(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException e, HttpServletRequest request){
        return build(HttpStatus.CONTENT_TOO_LARGE, "The file is too large", request);
    }

    //---------------------PropertyPrice----------------------------
    @ExceptionHandler(PropertyPriceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handlePriceNotFound(PropertyPriceNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(PropertyPriceAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handlePriceAlreadyExists(PropertyPriceAlreadyExistsException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    //-------------------------------User-------------------------------
    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleUserNotFound(UserNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleUserAlreadyExists(UserAlreadyExistsException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, e.getMessage(), request);
    }
    //------------------------------Agency------------------------------
    @ExceptionHandler(AgencyNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleAgencyNotFound(AgencyNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(AgencyAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleAgencyAlreadyExists(AgencyAlreadyExistsException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    @ExceptionHandler(AgencySignupNotSentException.class)
    public ResponseEntity<ApiErrorResponse> handleAgencySignupNotSent(AgencySignupNotSentException e, HttpServletRequest request){
        return build(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), request);
    }

    @ExceptionHandler(AgencyPendingVerificationException.class)
    public ResponseEntity<ApiErrorResponse> handleAgencyPendingVerification(AgencyPendingVerificationException e, HttpServletRequest request){
        return build(HttpStatus.FORBIDDEN, e.getMessage(), request);
    }

    @ExceptionHandler(InvalidAgencyCodeException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidAgencyCode(InvalidAgencyCodeException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    //---------------------------Property owner -----------------------
    @ExceptionHandler(PropertyOwnerAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handlePropertyOwnerAlreadyExists(PropertyOwnerAlreadyExistsException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    @ExceptionHandler(PropertyOwnerNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handlePropertyOwnerNotFound(PropertyOwnerNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    //--------------------------------People--------------------------
    @ExceptionHandler(PeopleNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handlePeopleNotFound(PeopleNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    //-----------------------------Property Contract-------------------
    @ExceptionHandler(PropertyContractNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handlePropertyContractNotFound(PropertyContractNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(PropertyContractOverlapException.class)
    public ResponseEntity<ApiErrorResponse> handlePropertyContractOverlap(PropertyContractOverlapException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    //-----------------------------Contract Party------------------------
    @ExceptionHandler(ContractPartyNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleContractPartyNotFound(ContractPartyNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(ContractPartyNotOwnerException.class)
    public ResponseEntity<ApiErrorResponse> handleContractPartyNotOwner(ContractPartyNotOwnerException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }
    //---------------------------------CRM------------------------------
    @ExceptionHandler(CrmPropertyNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCrmPropertyNotFound(CrmPropertyNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(OfferNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleOfferNotFound(OfferNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(CrmHistoryNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCrmHistoryNotFound(CrmHistoryNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(CrmAlertNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCrmAlertNotFound(CrmAlertNotFoundException e, HttpServletRequest request){
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    //Red de seguridad para los unique que no se controlan antes (direccion) o si dos
    //requests guardan el mismo dato a la vez. No se muestra el mensaje de MySQL al cliente
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException e, HttpServletRequest request){
        return build(HttpStatus.CONFLICT, "Some of the values are already registered", request);
    }

    //Los @Valid que fallan: junta los mensajes campo por campo en uno solo.
    //Tambien llegan aca los query params que no se pueden convertir al armar un objeto de filtros
    //(type=CASA en PropertySearchFilter); ahi el mensaje de Spring es una traza, se resume
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException e, HttpServletRequest request){
        List<String> messages = new ArrayList<>();
        for (FieldError fieldError : e.getBindingResult().getFieldErrors()){
            messages.add(fieldError.isBindingFailure()
                    ? "Invalid value for " + fieldError.getField()
                    : fieldError.getField() + ": " + fieldError.getDefaultMessage());
        }

        return build(HttpStatus.BAD_REQUEST, String.join(", ", messages), request);
    }


    //JSON roto, un campo que no existe (fail-on-unknown-properties=true) o un valor que no
    //entra en el enum. Sin esto Spring devolvia su propio formato de error y el front tenia
    //que saber leer dos formas distintas
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleNotReadable(HttpMessageNotReadableException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, "Malformed or invalid request body", request);
    }

    //El tipo del parametro no coincide: /api/properties/abc con id Long
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, "Invalid value for " + e.getName(), request);
    }

    //sort por un campo que la entidad no tiene: /api/properties?sort=foo. Sin esto era un 500
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidSort(PropertyReferenceException e, HttpServletRequest request){
        return build(HttpStatus.BAD_REQUEST, "Invalid sort property: " + e.getPropertyName(), request);
    }

    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String message, HttpServletRequest request){
        ApiErrorResponse body = new ApiErrorResponse(
                LocalDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI());

        return ResponseEntity.status(status).body(body);
    }
}
