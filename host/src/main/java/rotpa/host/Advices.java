package rotpa.host;

import java.awt.Graphics;

import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;
import rotpa.contracts.Dispatcher;

/**
 * The advice bodies Byte Buddy inlines into game methods. Each references only
 * {@link Dispatcher} (app classloader) and JDK types, never module types: the
 * no-classloader-leak invariant. Signatures name no game class, so resolving
 * them never loads the class being instrumented.
 */
final class Advices {
    private Advices() {
    }

    /** On the exit of {@code RotPUI.init}: the game's UI exists. */
    static final class Ready {
        private Ready() {
        }

        @Advice.OnMethodExit(suppress = Throwable.class)
        static void exit() {
            Dispatcher.markGameReady();
        }
    }

    /** Queues a method's entry with its arguments. */
    static final class Enter {
        private Enter() {
        }

        @Advice.OnMethodEnter(suppress = Throwable.class)
        static void enter(@Advice.Origin("#t.#m") String method, @Advice.AllArguments Object[] args) {
            Dispatcher.gameEvent(method, false, args, null);
        }
    }

    /** Queues a method's normal exit with its arguments and return value. */
    static final class Exit {
        private Exit() {
        }

        @Advice.OnMethodExit(suppress = Throwable.class)
        static void exit(@Advice.Origin("#t.#m") String method, @Advice.AllArguments Object[] args,
                @Advice.Return(typing = Assigner.Typing.DYNAMIC) Object result) {
            Dispatcher.gameEvent(method, true, args, result);
        }
    }

    /** On entry to a method the module must see as it happens (Dispatcher.gameCall). */
    static final class Sync {
        private Sync() {
        }

        @Advice.OnMethodEnter(suppress = Throwable.class)
        static void enter(@Advice.Origin("#t.#m") String method, @Advice.This Object self,
                @Advice.AllArguments Object[] args) {
            Dispatcher.gameCall(method, self, args);
        }
    }

    /** On the normal exit of a method whose result the module must see as it happens (Dispatcher.gameResult). */
    static final class SyncExit {
        private SyncExit() {
        }

        @Advice.OnMethodExit(suppress = Throwable.class)
        static void exit(@Advice.Origin("#t.#m") String method, @Advice.AllArguments Object[] args,
                @Advice.Return(typing = Assigner.Typing.DYNAMIC) Object result) {
            Dispatcher.gameResult(method, args, result);
        }
    }

    /** At the end of a paint method taking a Graphics: the mod draws over it. */
    static final class Paint {
        private Paint() {
        }

        @Advice.OnMethodExit(suppress = Throwable.class)
        static void exit(@Advice.Origin("#t") String type, @Advice.This Object self,
                @Advice.Argument(0) Graphics g) {
            Dispatcher.paint(type, self, g);
        }
    }
}
