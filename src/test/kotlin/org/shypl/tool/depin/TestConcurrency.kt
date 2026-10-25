package org.shypl.tool.depin

import java.util.concurrent.CyclicBarrier
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class TestConcurrency {
	
	@Test
	fun singleton_from_binding_produced_once() {
		val produced = AtomicInteger()
		val injector = Injector {
			bind<StubSlow, StubSlow>()
			addProduceObserverAfter<StubSlow> { _, _ -> produced.incrementAndGet() }
		}
		
		val objects = getConcurrently { injector.get<StubSlow>() }
		
		assertEquals(1, produced.get())
		assertEquals(1, objects.distinct().size)
	}
	
	@Test
	fun singleton_from_bind_annotation_produced_once() {
		val produced = AtomicInteger()
		val injector = Injector {
			addProduceObserverAfter<StubSlowAutoBinded> { _, _ -> produced.incrementAndGet() }
		}
		
		val objects = getConcurrently { injector.get<StubSlowAutoBinded>() }
		
		assertEquals(1, produced.get())
		assertEquals(1, objects.distinct().size)
	}
	
	private fun getConcurrently(threads: Int = 4, getter: () -> Any): List<Any> {
		val barrier = CyclicBarrier(threads)
		val results = arrayOfNulls<Any>(threads)
		
		(0 until threads)
			.map { i -> thread { barrier.await(); results[i] = getter() } }
			.forEach { it.join() }
		
		return results.map { it!! }
	}
	
	@Test
	fun singleton_producer_waiting_for_other_thread_not_deadlocked() {
		val injector = Injector {
			bind<StubEmpty, StubEmpty>()
			bindInjected<StubStorage> {
				var empty: StubEmpty? = null
				thread(isDaemon = true) { empty = get<StubEmpty>() }.join()
				StubStorageImpl().also { checkNotNull(empty) }
			}
		}
		
		var storage: StubStorage? = null
		val t = thread(isDaemon = true) { storage = injector.get<StubStorage>() }
		t.join(5000)
		
		assertNotNull(storage)
	}
}