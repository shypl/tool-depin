package org.shypl.tool.depin

import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TestProduceObserver {
	@Test
	fun before_produce() {
		var observed = false
		
		val injector = Injector {
			addProduceObserverBefore<StubAutoImplementation> {
				observed = true
			}
		}
		
		injector.get<StubAutoImplementation>()
		
		assertTrue(observed)
	}
	
	@Test
	fun before_after() {
		var observed: StubAutoImplementation? = null
		
		val injector = Injector {
			addProduceObserverAfter<StubAutoImplementation> { _, obj ->
				observed = obj
			}
		}
		
		val obj = injector.get<StubAutoImplementation>()
		
		assertSame(obj, observed)
	}
	
	@Test
	fun object_observed_once() {
		val before = AtomicInteger()
		val after = AtomicInteger()
		
		val injector = Injector {
			addProduceObserverBefore<StubObject> { before.incrementAndGet() }
			addProduceObserverAfter<StubObject> { _, _ -> after.incrementAndGet() }
		}
		
		injector.get<StubObject>()
		injector.get<StubObject>()
		
		assertEquals(1, before.get())
		assertEquals(1, after.get())
	}
}