package tenderhub.notifications.adapter.grpc

import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.SmartLifecycle
import org.springframework.stereotype.Component
import java.util.concurrent.TimeUnit

@Component
class NotificationGrpcServer(
    endpoint: NotificationGrpcEndpoint,
    @Value("\${tenderhub.grpc.port}") port: Int,
) : SmartLifecycle {
    private val server = NettyServerBuilder.forPort(port).addService(endpoint).build()

    @Volatile
    private var running = false

    override fun start() {
        server.start()
        running = true
    }

    override fun isRunning() = running

    override fun stop() {
        running = false
        server.shutdown()
        try {
            if (!server.awaitTermination(10, TimeUnit.SECONDS)) server.shutdownNow()
        } catch (_: InterruptedException) {
            server.shutdownNow()
            Thread.currentThread().interrupt()
        }
    }

    override fun getPhase(): Int = 0
}
