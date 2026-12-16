package pe.edu.unmsm.tamizaje.consent;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that processes personal data and therefore needs a current consent (RN05).
 * The guard is bound to the resolved handler, not to the request path, so path encodings cannot skip it.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresConsent {}
