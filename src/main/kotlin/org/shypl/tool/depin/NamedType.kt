package org.shypl.tool.depin

import org.shypl.tool.depin.internal.TypeKey
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.starProjectedType
import kotlin.reflect.jvm.jvmErasure
import kotlin.reflect.typeOf

/**
 * [fullType] keeps type arguments, so `List<String>` and `List<Int>` under one name are different bindings;
 * by default it is the star-projected [type]. Equality is by [name] and [fullType], ignoring its top-level nullability.
 */
data class NamedType<T : Any>(
	val type: KClass<T>,
	val name: String,
	val fullType: KType = type.starProjectedType,
) {
	init {
		require(fullType.jvmErasure.javaObjectType == type.javaObjectType) {
			"Full type '$fullType' does not match type '${type.qualifiedName}'"
		}
	}
	
	override fun equals(other: Any?): Boolean {
		return other is NamedType<*> && name == other.name && TypeKey.of(fullType) == TypeKey.of(other.fullType)
	}
	
	override fun hashCode(): Int {
		return 31 * name.hashCode() + TypeKey.of(fullType).hashCode()
	}
	
	override fun toString(): String {
		return "$name:${TypeKey.of(fullType)}"
	}
}

inline fun <reified T : Any> String.asNamedType(): NamedType<T> {
	return NamedType(T::class, this, typeOf<T>())
}
