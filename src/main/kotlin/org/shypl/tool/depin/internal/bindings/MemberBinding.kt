package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.InjectException
import org.shypl.tool.depin.internal.Binding
import org.shypl.tool.depin.internal.callUnwrapped
import kotlin.reflect.KCallable

internal class MemberBinding<T : Any>(
	private val obj: Any,
	private val member: KCallable<*>,
) : Binding<T> {
	override fun get(): T {
		@Suppress("UNCHECKED_CAST")
		return member.callUnwrapped(obj) as T?
			?: throw InjectException("Member '$member' binded to '${member.returnType}' returned null")
	}
}