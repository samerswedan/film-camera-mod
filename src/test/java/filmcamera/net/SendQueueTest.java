package filmcamera.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class SendQueueTest {
	@Test
	void sendQueuePacesChunks() {
		var q = new SendQueue<String>(4);
		var p = UUID.randomUUID();
		for (int i = 0; i < 10; i++) {
			q.enqueue(p, "c" + i);
		}
		assertEquals(4, q.drain(p).size());
		assertEquals(4, q.drain(p).size());
		assertEquals(2, q.drain(p).size());
	}

	@Test
	void sendQueueDedupes() {
		var q = new SendQueue<String>(10);
		var p = UUID.randomUUID();
		q.enqueue(p, "a");
		q.enqueue(p, "a");
		assertEquals(1, q.drain(p).size());
	}

	@Test
	void drainKeepsOrder() {
		var q = new SendQueue<String>(10);
		var p = UUID.randomUUID();
		q.enqueue(p, "a");
		q.enqueue(p, "b");
		assertEquals(List.of("a", "b"), q.drain(p));
	}

	@Test
	void clearDropsPlayerQueue() {
		var q = new SendQueue<String>(10);
		var p = UUID.randomUUID();
		q.enqueue(p, "a");
		q.clear(p);
		assertTrue(q.drain(p).isEmpty());
	}
}
