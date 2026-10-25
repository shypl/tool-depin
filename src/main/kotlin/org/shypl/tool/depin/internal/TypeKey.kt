package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.KVariance
import kotlin.reflect.full.starProjectedType
import kotlin.reflect.full.withNullability
import kotlin.reflect.jvm.jvmErasure

/**
 * Binding key of a type: classifier with type arguments, ignoring nullability and type annotations.
 * Classes are compared by `javaObjectType`, so keys from `typeOf`, `KClass` and reflected declarations match each other.
 * [type] is kept for subtype checks only and does not take part in equality.
 */
internal class TypeKey private constructor(
	val type: KType,
	private val classifier: Any,
	private val arguments: List<Argument?>,
) {
	val erasure: KClass<*>
		get() = type.jvmErasure
	
	/**
	 * `true` when every type argument is a star projection, as for keys of the [KClass]-based API.
	 */
	val isStarProjected: Boolean
		get() = arguments.all { it == null }
	
	override fun equals(other: Any?): Boolean {
		return other is TypeKey && classifier == other.classifier && arguments == other.arguments
	}
	
	override fun hashCode(): Int {
		return 31 * classifier.hashCode() + arguments.hashCode()
	}
	
	override fun toString(): String {
		return type.toString()
	}
	
	private data class Argument(val variance: KVariance, val key: TypeKey)
	
	companion object {
		fun of(type: KType): TypeKey {
			val classifier = type.classifier
				?: throw InjectException("Type '$type' cannot be used as a binding key")
			
			return TypeKey(
				type.withNullability(false),
				(classifier as? KClass<*>)?.javaObjectType ?: classifier,
				type.arguments.map { projection -> projection.type?.let { Argument(projection.variance!!, of(it)) } },
			)
		}
		
		fun of(clazz: KClass<*>): TypeKey {
			return of(clazz.starProjectedType)
		}
	}
}