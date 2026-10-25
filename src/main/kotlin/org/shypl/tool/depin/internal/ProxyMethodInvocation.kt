package org.shypl.tool.depin.internal

internal class ProxyMethodInvocation(member: ProxyFactoryMember) {
	
	private val target = member.target.resolveImplementation()
	private val arguments = member.compileArguments(target)
	
	fun invoke(injector: InjectorImpl, receivedArgs: Array<*>): Any {
		return injector.makeForFactory(target, arguments, receivedArgs)
	}
}