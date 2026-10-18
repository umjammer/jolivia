package org.dyndns.jkiddo.dmp;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface DMAPAnnotation {

    int hash() default -1;

    IDmapProtocolDefinition.DmapChunkDefinition type();

}