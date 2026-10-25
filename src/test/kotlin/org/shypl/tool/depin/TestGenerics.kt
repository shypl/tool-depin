package org.shypl.tool.depin

import kotlin.test.Test
import kotlin.test.assertEquals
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
}