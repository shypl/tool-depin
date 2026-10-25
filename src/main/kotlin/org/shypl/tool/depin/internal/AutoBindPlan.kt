package org.shypl.tool.depin.internal

import org.shypl.tool.depin.Bind
import org.shypl.tool.depin.InjectException
import kotlin.reflect.KCallable
import kotlin.reflect.KClass
import kotlin.reflect.KProperty
import kotlin.reflect.KType
import kotlin.reflect.KTypeParameter
import kotlin.reflect.KVisibility
import kotlin.reflect.full.allSuperclasses
import kotlin.reflect.full.allSupertypes
import kotlin.reflect.full.declaredMembers
import kotlin.reflect.full.extensionReceiverParameter
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.valueParameters
import kotlin.reflect.jvm.jvmErasure

/**
 * What `@Bind` annotations of a class register for each produced instance; computed once per class.
 * [supertypeKeys] and [members] are computed on first use, as [selfKey] alone is also needed for lookups by name.
 */
internal class AutoBindPlan private constructor(clazz: KClass<*>) {
	
	/**
	 * The key of the class itself: a [TypeKey], a [NameKey] for `@Bind("name")`, or `null` without `@Bind` on the class.
	 */
	val selfKey: BindingKey? = clazz.findAnnotation<Bind>()?.let {
		if (it.name.isEmpty()) TypeKey.of(clazz) else NameKey(it.name, TypeKey.of(clazz))
	}
	
	/**
	 * Direct and indirect supertypes marked by `@Bind`, with type arguments substituted, e.g. `Provider<String>`
	 * for `class A : Base<String>()` where `open class Base<T> : @Bind Provider<T>`.
	 */
	val supertypeKeys: List<TypeKey> by lazy {
		clazz.allSupertypes
			.filter { t -> t.annotations.any { it is Bind } }
			.map(::bindingKey)
			.distinct()
	}
	
	val members: List<Member> by lazy {
		clazz.members
			.filter { it.visibility == KVisibility.PUBLIC }
			.mapNotNull { member ->
				val bind = findBind(clazz, member)
					?: return@mapNotNull null
				
				if (member.valueParameters.isNotEmpty() || member.extensionReceiverParameter != null) {
					throw InjectException("Member '${clazz.qualifiedName}::${member.name}' with @Bind must not have parameters")
				}
				
				val key = bindingKey(member.returnType)
				Member(member, if (bind.name.isEmpty()) key else NameKey(bind.name, key))
			}
	}
	
	class Member(val callable: KCallable<*>, val key: BindingKey)
	
	companion object {
		private val plans = object : ClassValue<AutoBindPlan>() {
			override fun computeValue(type: Class<*>): AutoBindPlan {
				return AutoBindPlan(type.kotlin)
			}
		}
		
		fun of(clazz: KClass<*>): AutoBindPlan {
			return plans.get(clazz.java)
		}
		
		/**
		 * A type that is a type parameter, e.g. `val value: T` of a generic class, is bound as its erasure, like the class itself.
		 */
		private fun bindingKey(type: KType): TypeKey {
			return if (type.classifier is KTypeParameter) TypeKey.of(type.jvmErasure) else TypeKey.of(type)
		}
		
		/**
		 * `@Bind` of the member or, for a property or a function without parameters, of a declaration it overrides.
		 */
		private fun findBind(clazz: KClass<*>, member: KCallable<*>): Bind? {
			member.findAnnotation<Bind>()?.let { return it }
			
			if (!member.isBindable()) {
				return null
			}
			
			return clazz.allSuperclasses.firstNotNullOfOrNull { superclass ->
				superclass.declaredMembers
					.find { it.name == member.name && it.isBindable() && (it is KProperty<*>) == (member is KProperty<*>) }
					?.findAnnotation<Bind>()
			}
		}
		
		private fun KCallable<*>.isBindable(): Boolean {
			return valueParameters.isEmpty() && extensionReceiverParameter == null
		}
	}
}