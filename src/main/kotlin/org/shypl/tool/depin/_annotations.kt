package org.shypl.tool.depin

import kotlin.reflect.KClass

@Target(AnnotationTarget.CLASS)
annotation class Inject

/**
 * On a class, binds its instance on first production; on a supertype in the class header, also binds it as that supertype,
 * including supertypes inherited from superclasses. On a member, binds the value of a public property or a function
 * without parameters, including inherited ones and ones overriding an annotated declaration.
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.TYPE)
annotation class Bind(val name: String = "")

@Target(AnnotationTarget.CLASS)
annotation class Factory

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class Implementation(val type: KClass<*>)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Named(val name: String = "")
