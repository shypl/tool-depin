package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import kotlin.reflect.KClass
import kotlin.reflect.KClassifier
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.KVariance
import kotlin.reflect.full.isSubtypeOf
import kotlin.reflect.full.starProjectedType
import kotlin.reflect.full.withNullability
import kotlin.reflect.jvm.jvmErasure
import kotlin.reflect.typeOf

/**
 * Binding key of a type: classifier with type arguments, ignoring top-level nullability and type annotations.
 * A type argument that is a type parameter, e.g. `T` in `Provider<T>` declared by a generic class, counts as a star projection,
 * as it is unknown when the class is produced by its erasure.
 * Kotlin read-only and mutable collection types (e.g. `List` and `MutableList`) share a JVM class but have different keys,
 * and a mutable type does not accept a binding of a read-only one. Keys of the [KClass]-based API cannot tell them apart,
 * as `MutableList::class` is `List::class`, so such a binding is supplied for both.
 * Classes are compared by `javaObjectType`, so keys from `typeOf`, `KClass` and reflected declarations match each other.
 * [type] is kept for subtype checks only and does not take part in equality.
 */
internal class TypeKey private constructor(
	val type: KType,
	val erasure: KClass<*>,
	private val classifier: Any,
	private val mutable: Boolean,
	private val arguments: List<Argument?>,
) : BindingKey {
	
	/**
	 * The star-projected read-only key of [erasure], as made by the [KClass]-based API.
	 */
	val erasureKey: TypeKey
		get() = of(erasure)
	
	/**
	 * `true` when every type argument is a star projection, as for keys of the [KClass]-based API.
	 */
	val isStarProjected: Boolean
		get() = arguments.all { it == null }
	
	/**
	 * `true` for a generic class, with or without concrete type arguments.
	 */
	val hasArguments: Boolean
		get() = arguments.isNotEmpty()
	
	/**
	 * `true` when the type is a type parameter, e.g. `T` of a constructor parameter of a generic class.
	 */
	val isTypeParameter: Boolean
		get() = classifier !is Class<*>
	
	/**
	 * Whether a binding of [key], sharing the erasure with this one, may be supplied for this type:
	 * a mutable collection type does not accept a read-only one.
	 */
	fun accepts(key: TypeKey): Boolean {
		return !mutable || key.mutable
	}
	
	override fun equals(other: Any?): Boolean {
		return other is TypeKey && classifier == other.classifier && mutable == other.mutable && arguments == other.arguments
	}
	
	override fun hashCode(): Int {
		return (31 * classifier.hashCode() + mutable.hashCode()) * 31 + arguments.hashCode()
	}
	
	override fun toString(): String {
		return type.toString()
	}
	
	private data class Argument(val variance: KVariance, val key: TypeKey, val nullable: Boolean)
	
	companion object {
		private val classKeys = object : ClassValue<TypeKey>() {
			override fun computeValue(type: Class<*>): TypeKey {
				val clazz = type.kotlin
				return TypeKey(clazz.starProjectedType, clazz, clazz.javaObjectType, false, clazz.typeParameters.map { null })
			}
		}
		
		private val mutableCollectionTypes: Map<Class<*>, KType> = listOf(
			typeOf<MutableIterator<*>>(),
			typeOf<MutableIterable<*>>(),
			typeOf<MutableCollection<*>>(),
			typeOf<MutableList<*>>(),
			typeOf<MutableListIterator<*>>(),
			typeOf<MutableSet<*>>(),
			typeOf<MutableMap<*, *>>(),
			typeOf<MutableMap.MutableEntry<*, *>>(),
		).associateBy { it.jvmErasure.java }
		
		fun of(type: KType): TypeKey {
			val classifier = type.classifier
				?: throw InjectException("Type '$type' cannot be used as a binding key")
			
			if (classifier is KClass<*> && type.arguments.isEmpty()) {
				return of(classifier)
			}
			
			val nonNullType = type.withNullability(false)
			
			return TypeKey(
				nonNullType,
				type.jvmErasure,
				(classifier as? KClass<*>)?.javaObjectType ?: classifier,
				isMutableCollection(classifier, nonNullType),
				type.arguments.map { projection ->
					projection.type
						?.takeUnless { it.classifier is KTypeParameter }
						?.let { Argument(projection.variance!!, of(it), it.isMarkedNullable) }
				},
			)
		}
		
		fun of(clazz: KClass<*>): TypeKey {
			return classKeys.get(clazz.java)
		}
		
		/**
		 * A platform collection type of a Java declaration, rendered as `(Mutable)List<…>!`, may be read-only or mutable,
		 * so it is not mutable here; reflection has no public API to tell it apart other than the rendering.
		 */
		private fun isMutableCollection(classifier: KClassifier, type: KType): Boolean {
			val mutableType = (classifier as? KClass<*>)?.let { mutableCollectionTypes[it.java] }
				?: return false
			return type.isSubtypeOf(mutableType) && "(Mutable)" !in type.toString().substringBefore('<')
		}
	}
}