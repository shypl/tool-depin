package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.internal.Binding

/**
 * Equality is the identity of [instance], so bindings of the same object registered under different keys are treated as one.
 */
internal class InstanceBinding<T : Any>(
	private val instance: T,
) : Binding<T> {
	override fun get(): T {
		return instance
	}
	
	override fun equals(other: Any?): Boolean {
		return other is InstanceBinding<*> && other.instance === instance
	}
	
	override fun hashCode(): Int {
		return System.identityHashCode(instance)
	}
}