package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import org.shypl.tool.depin.Injector
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.full.isSubtypeOf
import kotlin.reflect.full.withNullability
import kotlin.reflect.jvm.jvmErasure

internal class Registry {
	private val typeBindings = ConcurrentHashMap<TypeKey, Binding<*>>()
	private val nameBindings = ConcurrentHashMap<NameKey, Binding<*>>()
	
	/**
	 * Keys with concrete type arguments by the [TypeKey.erasureKey] of their erasure, for lookups like `get(List::class)`.
	 */
	private val concreteTypeKeys = ConcurrentHashMap<TypeKey, MutableSet<TypeKey>>()
	private val concreteNameKeys = ConcurrentHashMap<NameKey, MutableSet<NameKey>>()
	
	private val smartClassProducers = ConcurrentLinkedQueue<Injector.(KClass<*>) -> Any?>()
	private val smartParameterProducers = ConcurrentLinkedQueue<Injector.(KParameter) -> Any?>()
	private val produceObserversBefore = ConcurrentLinkedQueue<(KClass<*>) -> Unit>()
	private val produceObserversAfter = ConcurrentLinkedQueue<(KClass<*>, Any) -> Unit>()
	private val observedObjects = ConcurrentHashMap.newKeySet<Any>()
	private val injectorKey = TypeKey.of(Injector::class)
	
	
	fun hasBinding(key: TypeKey): Boolean {
		return typeBindings.containsKey(key)
	}
	
	fun hasBinding(key: NameKey): Boolean {
		return nameBindings.containsKey(key)
	}
	
	/*
	 * A key is indexed before its binding is put, so a concurrent lookup never misses a put binding;
	 * lookups skip indexed keys whose binding is not put yet.
	 */
	
	fun setBinding(key: TypeKey, binding: Binding<*>) {
		indexConcrete(key)
		typeBindings[key] = binding
	}
	
	fun setBinding(key: NameKey, binding: Binding<*>) {
		indexConcrete(key)
		nameBindings[key] = binding
	}
	
	fun addBinding(key: TypeKey, binding: Binding<*>): Boolean {
		indexConcrete(key)
		return typeBindings.putIfAbsent(key, binding) == null
	}
	
	fun addBinding(key: NameKey, binding: Binding<*>): Boolean {
		indexConcrete(key)
		return nameBindings.putIfAbsent(key, binding) == null
	}
	
	private fun indexConcrete(key: TypeKey) {
		if (!key.isStarProjected) {
			concreteTypeKeys.computeIfAbsent(key.erasureKey) { ConcurrentHashMap.newKeySet() }.add(key)
		}
	}
	
	private fun indexConcrete(key: NameKey) {
		if (!key.type.isStarProjected) {
			concreteNameKeys.computeIfAbsent(NameKey(key.name, key.type.erasureKey)) { ConcurrentHashMap.newKeySet() }.add(key)
		}
	}
	
	fun addSmartProducerForClass(producer: Injector.(KClass<*>) -> Any?) {
		smartClassProducers.add(producer)
	}
	
	fun addSmartProducerForParameter(producer: Injector.(KParameter) -> Any?) {
		smartParameterProducers.add(producer)
	}
	
	fun addProduceObserver(observer: (KClass<*>) -> Unit) {
		produceObserversBefore.add(observer)
	}
	
	fun addProduceObserver(observer: (KClass<*>, Any) -> Unit) {
		produceObserversAfter.add(observer)
	}
	
	@Suppress("UNCHECKED_CAST")
	fun <T : Any> getBinding(clazz: KClass<T>): Binding<T>? {
		return getBinding(TypeKey.of(clazz)) as Binding<T>?
	}
	
	fun getBinding(type: KType): Binding<*>? {
		return getBinding(TypeKey.of(type))
	}
	
	/**
	 * Exact match first, then the binding made by the [KClass]-based API for the erasure,
	 * then, for a star-projected generic type, the only acceptable binding of its erasure with concrete type arguments.
	 */
	fun getBinding(key: TypeKey): Binding<*>? {
		typeBindings[key]?.let { return it }
		
		val erasureKey = key.erasureKey
		if (erasureKey != key) {
			typeBindings[erasureKey]?.let { return it }
		}
		
		if (!key.isStarProjected || !key.hasArguments) {
			return null
		}
		
		return concreteTypeKeys[erasureKey]
			?.filter(key::accepts)
			?.mapNotNull { k -> typeBindings[k]?.let { k to it } }
			?.let { selectSingle("'$key'", it.toMap()) }
	}
	
	/**
	 * The same lookup order as for typed bindings, within bindings of the same name.
	 */
	fun getBinding(key: NameKey): Binding<*>? {
		nameBindings[key]?.let { return it }
		
		val erasureKey = NameKey(key.name, key.type.erasureKey)
		if (erasureKey != key) {
			nameBindings[erasureKey]?.let { return it }
		}
		
		if (!key.type.isStarProjected || !key.type.hasArguments) {
			return null
		}
		
		return concreteNameKeys[erasureKey]
			?.filter { key.type.accepts(it.type) }
			?.mapNotNull { k -> nameBindings[k]?.let { k to it } }
			?.let { selectSingle("'$key'", it.toMap()) }
	}
	
	/**
	 * Named bindings matching [name] take precedence over typed ones.
	 * A star-projected binding matches by erasure, others by subtyping of the full type; the erasure is checked first, as it is cheap.
	 * The binding of the injector itself is not considered, as it would match every parameter of type `Any`.
	 * Throws [InjectException] when more than one distinct binding matches within a group.
	 */
	fun findBindingSimilar(name: String, type: KType): Binding<*>? {
		val target = type.withNullability(false)
		val erasure = type.jvmErasure.javaObjectType
		val matches = { key: TypeKey ->
			erasure.isAssignableFrom(key.erasure.javaObjectType) && (key.isStarProjected || key.type.isSubtypeOf(target))
		}
		val description = "parameter '$name:$type'"
		
		return selectSingle(description, nameBindings.filterKeys { it.name == name && matches(it.type) })
			?: selectSingle(description, typeBindings.filterKeys { it != injectorKey && matches(it) })
	}
	
	private fun selectSingle(description: String, candidates: Map<*, Binding<*>>): Binding<*>? {
		val bindings = candidates.values.distinct()
		if (bindings.size > 1) {
			throw InjectException("Ambiguous bindings for $description: " + candidates.keys.joinToString { "'$it'" })
		}
		return bindings.firstOrNull()
	}
	
	fun trySmartProduce(injector: Injector, clazz: KClass<*>): Any? {
		for (producer in smartClassProducers) {
			producer(injector, clazz)?.let {
				checkSmartProduced(it, clazz) { "class '$clazz'" }
				return it
			}
		}
		return null
	}
	
	fun trySmartProduce(injector: Injector, parameter: KParameter): Any? {
		for (producer in smartParameterProducers) {
			producer(injector, parameter)?.let {
				checkSmartProduced(it, parameter.type.jvmErasure) { "parameter '$parameter'" }
				return it
			}
		}
		return null
	}
	
	private inline fun checkSmartProduced(value: Any, type: KClass<*>, target: () -> String) {
		if (!type.isInstance(value)) {
			throw InjectException("Smart producer returned '${value::class.qualifiedName}' that is not '${type.qualifiedName}' for ${target()}")
		}
	}
	
	/**
	 * Returns `true` only the first time for the same object, so observers see an `object` declaration once.
	 */
	fun markObserved(obj: Any): Boolean {
		return observedObjects.add(obj)
	}
	
	fun observeProduceBefore(clazz: KClass<*>) {
		produceObserversBefore.forEach { it(clazz) }
	}
	
	fun observeProduceAfter(clazz: KClass<*>, obj: Any) {
		produceObserversAfter.forEach { it(clazz, obj) }
	}
}