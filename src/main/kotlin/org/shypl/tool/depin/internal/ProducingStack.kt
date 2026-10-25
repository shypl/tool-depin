package org.shypl.tool.depin.internal

internal class ProducingStack : Iterable<Any> {
	private val list = object : ThreadLocal<MutableList<Any>>() {
		override fun initialValue(): MutableList<Any> = mutableListOf()
	}
	
	fun contains(entry: Any): Boolean {
		return list.get().contains(entry)
	}
	
	fun add(entry: Any) {
		list.get().add(entry)
	}
	
	fun remove() {
		list.get().apply { removeAt(lastIndex) }
	}
	
	override fun iterator(): Iterator<Any> {
		return list.get().iterator()
	}
}
