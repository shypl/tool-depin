package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import kotlin.reflect.full.valueParameters
import kotlin.reflect.jvm.jvmErasure

/**
 * A member returning an interface or an abstract class, e.g. another factory, takes no parameters and gets its result
 * from the injector, so bindings of that type, including `bindFactory`, are respected.
 * Other members produce a new instance of their target class from the member arguments.
 */
internal class ProxyMethodInvocation(member: ProxyFactoryMember) {
	
	private val target = member.target.resolveImplementation()
	private val delegated = target.java.isInterface || target.isAbstract || target.isSealed
	
	/**
	 * The declared return type, keeping type arguments for the lookup, unless the target was replaced by an implementation.
	 */
	private val delegatedType = member.member.returnType.takeIf { delegated && it.jvmErasure == target }
	private val arguments =
		if (delegated) emptyList()
		else member.compileArguments(target)
	
	init {
		if (delegated && member.member.valueParameters.isNotEmpty()) {
			throw InjectException(
				"Member '${member.clazz.qualifiedName}:${member.member.name}' returns '$target' that cannot be instantiated, so it must not have parameters"
			)
		}
	}
	
	fun invoke(injector: InjectorImpl, receivedArgs: Array<*>): Any {
		return when {
			delegatedType != null -> injector.get(delegatedType)
			delegated             -> injector.get(target)
			else                  -> injector.makeForFactory(target, arguments, receivedArgs)
		}
	}
}