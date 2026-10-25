package org.shypl.tool.depin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class TestInjectCallable {
	
	@Test
	fun member() {
		val injector = Injector { bind<StubEmpty, StubEmpty>() }
		
		assertSame(injector.get<StubEmpty>(), injector.inject(StubInjectTarget::member)(StubInjectTarget()))
	}
	
	@Test
	fun bound_member() {
		val injector = Injector { bind<StubEmpty, StubEmpty>() }
		val target = StubInjectTarget()
		
		assertSame(injector.get<StubEmpty>(), injector.inject(target::member)(target))
	}
	
	@Test
	fun top_level() {
		val injector = Injector { bind<StubEmpty, StubEmpty>() }
		
		assertSame(injector.get<StubEmpty>(), injector.inject(::stubTopLevel)(Any()))
	}
	
	@Test
	fun extension() {
		val injector = Injector { bind<StubEmpty, StubEmpty>() }
		val target = StubInjectTarget()
		
		val (receiver, empty) = injector.inject(StubInjectTarget::stubExtension)(target)
		
		assertSame(target, receiver)
		assertSame(injector.get<StubEmpty>(), empty)
	}
	
	@Test
	fun default_value() {
		val injector = Injector {}
		
		assertEquals(7, injector.inject(StubInjectTarget::withDefault)(StubInjectTarget()))
	}
	
	@Test
	fun exception_not_wrapped() {
		val injector = Injector {}
		
		assertFailsWith<IllegalStateException> {
			injector.inject(StubInjectTarget::throwing)(StubInjectTarget())
		}
	}
}