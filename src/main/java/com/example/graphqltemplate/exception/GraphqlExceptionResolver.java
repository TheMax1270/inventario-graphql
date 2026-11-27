package com.example.graphqltemplate.exception;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.graphql.execution.*;
import org.springframework.stereotype.Component;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.RedisConnectionFailureException;
@Component
public class GraphqlExceptionResolver extends DataFetcherExceptionResolverAdapter {
 @Override protected GraphQLError resolveToSingleError(Throwable ex,DataFetchingEnvironment env) {
  if(ex instanceof ValidacionException) return GraphqlErrorBuilder.newError(env).errorType(ErrorType.BAD_REQUEST).message(ex.getMessage()).build();
  if(ex instanceof org.springframework.validation.BindException) return GraphqlErrorBuilder.newError(env).errorType(ErrorType.BAD_REQUEST).message("Argumentos invalidos: verifique IDs numericos y tipos de entrada.").build();
  if(ex instanceof DataIntegrityViolationException) return GraphqlErrorBuilder.newError(env).errorType(ErrorType.BAD_REQUEST).message("Conflicto de integridad. Verifique los datos o reintente si hubo registros simultaneos.").build();
  if(ex instanceof DataAccessException || ex instanceof RedisConnectionFailureException) return GraphqlErrorBuilder.newError(env).errorType(ErrorType.INTERNAL_ERROR).message("Servicio de persistencia o cache no disponible; consulte el estado antes de reintentar el registro.").build();
  return null;
 }
}
