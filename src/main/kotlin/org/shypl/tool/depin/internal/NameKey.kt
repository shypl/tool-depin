package org.shypl.tool.depin.internal

import org.shypl.tool.depin.NamedType

internal data class NameKey(
	val name: String,
	val type: TypeKey,
) : BindingKey {
	override fun toString(): String {
		return "$name:$type"
	}
	
	companion object {
		fun of(name: NamedType<*>): NameKey {
			return NameKey(name.name, TypeKey.of(name.fullType))
		}
	}
}