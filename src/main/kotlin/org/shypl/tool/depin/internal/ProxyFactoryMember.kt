package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.full.isSubtypeOf
import kotlin.reflect.full.valueParameters

internal typealias ProxyFactoryMemberArgument = (InjectorImpl, Array<*>) -> Any?

internal class ProxyFactoryMember(
	val clazz: KClass<*>,
	val member: KFunction<*>,
	var target: KClass<*>,
) {
	
	/**
	 * A member parameter is passed to a constructor parameter of the same type or of its supertype;
	 * among several candidates an exact type wins, then a matching name, then the declaration order.
	 */
	fun compileArguments(target: KClass<*>): List<ProxyFactoryMemberArgument> {
		
		target.checkClassInjectable()
		
		val classParameters =
			if (target.objectInstance != null) emptyList()
			else target.extractPrimaryConstructor().valueParameters
		val memberParameters = member.valueParameters.toMutableList()
		
		val args = classParameters.map { classParameter ->
			val suitableMemberParameters = memberParameters
				.filter { it.type == classParameter.type }
				.ifEmpty { memberParameters.filter { it.type.isSubtypeOf(classParameter.type) } }
			
			if (suitableMemberParameters.isNotEmpty()) {
				val memberParameter =
					if (suitableMemberParameters.size == 1) suitableMemberParameters[0]
					else suitableMemberParameters.find { it.name == classParameter.name } ?: suitableMemberParameters[0]
				
				memberParameters.remove(memberParameter)
				
				createReceivableArgument(memberParameter.index - 1)
			}
			else {
				createInjectableArgument(classParameter)
			}
		}
		
		if (memberParameters.isNotEmpty()) {
			throw InjectException("Failed to associate value parameters of member '${clazz.qualifiedName}:${member.name}' to class constructor '$target'")
		}
		
		return args
	}
	
	private fun createReceivableArgument(index: Int): ProxyFactoryMemberArgument {
		return { _, args -> args[index] }
	}
	
	private fun createInjectableArgument(parameter: KParameter): ProxyFactoryMemberArgument {
		return { injector, _ -> injector.getArgument(parameter) }
	}
}