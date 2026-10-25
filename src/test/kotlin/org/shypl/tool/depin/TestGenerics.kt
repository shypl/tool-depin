package org.shypl.tool.depin

import kotlin.reflect.jvm.jvmErasure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class TestGenerics {
	
	@Test
	fun bind_by_type_arguments() {
		val strings = listOf("a")
		val ints = listOf(1)
		
		val injector = Injector(strong = true) {
			bind(strings)
			bind(ints)
		}
		
		assertSame(strings, injector.get<List<String>>())
		assertSame(ints, injector.get<List<Int>>())
		
		val consumer = injector.get<StubGenericConsumer>()
		assertSame(strings, consumer.strings)
		assertSame(ints, consumer.ints)
	}
	
	@Test
	fun star_projected_binding_as_fallback() {
		val strings = listOf("a")
		
		val injector = Injector {
			bindInstance(List::class, strings)
		}
		
		assertSame(strings, injector.get<StubListConsumer>().strings)
		assertSame(strings, injector.get<List<String>>())
	}
	
	@Test
	fun bind_by_InjectBind_on_generic_interface() {
		val injector = Injector {}
		
		val provider = injector.get<StubStringProvider>()
		
		assertSame(provider, injector.get<StubProviderConsumer>().provider)
		assertEquals("provided", injector.get<StubProvider<String>>().provide())
	}
	
	@Test
	fun type_parameter_by_erasure() {
		val storage = StubStorageImpl()
		val injector = Injector {
			bind<StubStorage>(storage)
			bind(StubStorageImpl())
		}
		
		assertSame(storage, injector.get<StubTypeParameterHolder<StubStorage>>().storage)
	}
	
	@Test
	fun named_by_type_arguments() {
		val strings = listOf("a")
		val ints = listOf(1)
		
		val injector = Injector(strong = true) {
			bindInstance("values".asNamedType<List<String>>(), strings)
			bindInstance("values".asNamedType<List<Int>>(), ints)
		}
		
		val consumer = injector.get<StubNamedGenericConsumer>()
		assertSame(strings, consumer.strings)
		assertSame(ints, consumer.ints)
	}
	
	@Test
	fun nullable_type_argument_is_distinct() {
		val strings = listOf("a")
		val nullableStrings = listOf<String?>(null)
		
		val injector = Injector(strong = true) {
			bind(strings)
			bind(nullableStrings)
		}
		
		assertSame(nullableStrings, injector.get<StubNullableArgumentConsumer>().strings)
	}
	
	@Test
	fun class_lookup_finds_single_generic_binding() {
		val strings = listOf("a")
		val injector = Injector {
			bind(strings)
		}
		
		assertSame(strings, injector.get(List::class))
	}
	
	@Test
	fun fail_on_class_lookup_with_several_generic_bindings() {
		val injector = Injector {
			bind(listOf("a"))
			bind(listOf(1))
		}
		
		assertFailsWith<InjectException> {
			injector.get(List::class)
		}
	}
	
	@Test
	fun bind_by_InjectBind_inherited() {
		val injector = Injector {}
		
		val provider = injector.get<StubDerivedProvider>()
		
		assertSame(provider, injector.get<StubProvider<String>>())
		assertEquals("derived", injector.get<String>())
	}
	
	@Test
	fun bind_by_InjectBind_on_supertype_with_own_type_parameter() {
		val injector = Injector {}
		
		val provider = injector.get(StubGenericProvider::class)
		
		assertSame<Any>(provider, injector.get<StubProviderConsumer>().provider)
	}
	
	@Test
	fun bind_by_InjectBind_on_member_with_own_type_parameter() {
		val injector = Injector {}
		
		val holder = injector.get(StubGenericHolder::class)
		
		assertSame<Any>(holder.list, injector.get<StubListConsumer>().strings)
	}
	
	@Test
	fun read_only_list_not_supplied_as_mutable() {
		val injector = Injector {
			bind(listOf("a"))
		}
		
		assertFailsWith<InjectException> {
			injector.get<StubMutableListConsumer>()
		}
	}
	
	@Test
	fun mutable_list_supplied_as_read_only() {
		val strings = mutableListOf("a")
		val injector = Injector {
			bind(strings)
		}
		
		assertSame(strings, injector.get<StubListConsumer>().strings)
		assertSame(strings, injector.get<StubMutableListConsumer>().strings)
	}
	
	@Test
	fun read_only_and_mutable_lists_bound_apart() {
		val strings = listOf("a")
		val mutableStrings = mutableListOf("b")
		
		val injector = Injector(strong = true) {
			bind(strings)
			bind(mutableStrings)
		}
		
		assertSame(strings, injector.get<StubListConsumer>().strings)
		assertSame(mutableStrings, injector.get<StubMutableListConsumer>().strings)
	}
	
	@Test
	fun proxyFactory_member_returning_generic_interface() {
		val strings = object : StubProvider<String> {
			override fun provide() = "s"
		}
		val ints = object : StubProvider<Int> {
			override fun provide() = 1
		}
		
		val injector = Injector {
			bind<StubProvider<String>>(strings)
			bind<StubProvider<Int>>(ints)
		}
		
		assertSame(strings, injector.get<StubProviderFactory>().strings())
	}
	
	@Test
	fun java_platform_collection_accepts_read_only() {
		val strings = listOf("a")
		val injector = Injector {
			bind<Collection<String>>(strings)
		}
		
		val constructor = ArrayList::class.constructors.single {
			it.parameters.singleOrNull()?.type?.jvmErasure == Collection::class
		}
		
		assertSame(strings, injector.getArguments(constructor.parameters).values.single())
	}
}