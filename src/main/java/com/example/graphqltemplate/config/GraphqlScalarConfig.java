package com.example.graphqltemplate.config;
import graphql.language.*;
import graphql.GraphQLContext;
import graphql.execution.CoercedVariables;
import java.util.Locale;
import graphql.schema.*;
import java.math.*;
import org.springframework.context.annotation.*;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;
@Configuration
public class GraphqlScalarConfig {
 @Bean RuntimeWiringConfigurer scalars() {
  return wiring->wiring.scalar(GraphQLScalarType.newScalar().name("BigDecimal").description("Decimal exacto transportado como cadena JSON")
   .coercing(new Coercing<BigDecimal,String>() {
    @Override public String serialize(Object value,GraphQLContext context,Locale locale) { if(value instanceof BigDecimal d) return d.toPlainString();throw new CoercingSerializeException("Decimal invalido"); }
    @Override public BigDecimal parseValue(Object value,GraphQLContext context,Locale locale) { try { if(value instanceof String s) return new BigDecimal(s);if(value instanceof Integer || value instanceof Long || value instanceof BigInteger || value instanceof BigDecimal) return new BigDecimal(value.toString()); } catch(NumberFormatException e) { } throw new CoercingParseValueException("BigDecimal requiere una cadena decimal exacta, por ejemplo 12.50"); }
    @Override public BigDecimal parseLiteral(Value<?> value,CoercedVariables variables,GraphQLContext context,Locale locale) { try { if(value instanceof StringValue s) return new BigDecimal(s.getValue());if(value instanceof IntValue i) return new BigDecimal(i.getValue());if(value instanceof FloatValue f) return f.getValue(); } catch(NumberFormatException e) { } throw new CoercingParseLiteralException("Literal decimal invalido"); }
   }).build()).scalar(GraphQLScalarType.newScalar().name("Long").description("Entero de 64 bits; salida como cadena JSON")
   .coercing(new Coercing<Long,String>() {
    @Override public String serialize(Object value,GraphQLContext context,Locale locale) { if(value instanceof Long l) return l.toString();throw new CoercingSerializeException("Long invalido"); }
    @Override public Long parseValue(Object value,GraphQLContext context,Locale locale) { try { return new BigDecimal(value.toString()).longValueExact(); } catch(Exception e) { throw new CoercingParseValueException("Long invalido"); } }
    @Override public Long parseLiteral(Value<?> value,CoercedVariables variables,GraphQLContext context,Locale locale) { if(value instanceof IntValue i) try { return i.getValue().longValueExact(); } catch(ArithmeticException e) { } throw new CoercingParseLiteralException("Long invalido"); }
   }).build());
 }
}
