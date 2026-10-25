package org.shypl.tool.depin

import kotlin.test.Test
import kotlin.test.assertFailsWith

class TestCircularDependency {
	@Test
	fun test() {
		val injector = Injector {}
		
		assertFailsWith<InjectException>{
			injector.get<StubCircularA>()
		}
	}
	
	@Test
	fun through_binding() {
		val injector = Injector {
			bindInjected<StubStorage> { get<StubStorage>() }
		}
		
		assertFailsWith<InjectException> {
			injector.get<StubStorage>()
		}
	}
	
	@Test
	fun through_supplier_binding() {
		val injector = Injector {
			bindSupplierInjected<StubStorage> { get<StubStorage>() }
		}
		
		assertFailsWith<InjectException> {
			injector.get<StubStorage>()
		}
	}
	
	@Test
	fun through_named_binding() {
		val name = stubNameStorage
		val injector = Injector {
			bindInjected(name) { get(name) }
		}
		
		assertFailsWith<InjectException> {
			injector.get(name)
		}
	}
}