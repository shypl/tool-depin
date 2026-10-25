package org.shypl.tool.depin.internal

import org.shypl.tool.depin.Binder
import org.shypl.tool.depin.Implementation
import org.shypl.tool.depin.InjectException
import java.lang.reflect.Method
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KVisibility
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.jvm.javaMethod
import kotlin.reflect.jvm.jvmErasure

/**
 * Members are compiled once, on the first [build], after all [bind] calls; every built proxy shares them.
 * Non-abstract members (default methods) are not proxied and keep their own implementation.
 */
internal class ProxyFactoryBuilder<T : Any>(
	private val clazz: KClass<T>,
) : Binder.FactoryBinder {
	
	private val members: List<ProxyFactoryMember> = clazz.members
		.filter { it.visibility == KVisibility.PUBLIC && it.isAbstract && !(it is KFunction<*> && it.javaMethod?.declaringClass == Any::class.java) }
		.map {
			if (it is KFunction<*>)
				ProxyFactoryMember(clazz, it, extractTarget(it))
			else
				throw InjectException("Only functions are allowed in proxy factory '${clazz.qualifiedName}', found '${it.name}'")
		}
	
	private val invocations: Map<Method, ProxyMethodInvocation> by lazy {
		members.associate { it.member.javaMethod!! to ProxyMethodInvocation(it) }
	}
	
	override fun <T : Any> bind(clazz: KClass<T>, implementation: KClass<out T>): Binder.FactoryBinder {
		val memberProxies = members.filter { it.member.returnType.jvmErasure == clazz }
		if (memberProxies.isEmpty()) {
			throw InjectException("Member for return type '${clazz}' not found in type '${this.clazz}'")
		}
		memberProxies.forEach { it.target = implementation }
		return this
	}
	
	private fun extractTarget(member: KFunction<*>): KClass<*> {
		val returnType = member.returnType.jvmErasure
		val implementation = member.findAnnotation<Implementation>()?.type
			?: return returnType
		
		if (!implementation.isSubclassOf(returnType)) {
			throw InjectException("Implementation '$implementation' of member '${clazz.qualifiedName}:${member.name}' is not a subtype of '$returnType'")
		}
		return implementation
	}
	
	fun build(injector: InjectorImpl): T {
		return createProxyFactory(injector, clazz, invocations)
	}
}