package com.zaalima.orchestrator.grpc;

import com.zaalima.orchestrator.core.*;
import io.grpc.*;
import io.grpc.stub.StreamObserver;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

@Component
public class GrpcServer implements SmartLifecycle {
    private static final Metadata.Key<String> TOKEN =
            Metadata.Key.of("x-agent-token", Metadata.ASCII_STRING_MARSHALLER);

    private final AgentRegistry registry;
    private final TokenVerifier verifier;
    private final int port;
    private Server server;

    public GrpcServer(AgentRegistry registry, TokenVerifier verifier,
                      @Value("${orchestrator.grpc-port}") int port) {
        this.registry = registry;
        this.verifier = verifier;
        this.port = port;
    }

    private final class Service extends AgentServiceGrpc.AgentServiceImplBase {
        @Override
        public void register(RegisterRequest request, StreamObserver<RegisterReply> out) {
            try {
                var agent = registry.register(request.getName(), request.getEndpoint(), request.getCapabilitiesList());
                out.onNext(RegisterReply.newBuilder().setAgentId(agent.id()).build());
                out.onCompleted();
            } catch (IllegalArgumentException e) {
                out.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
            }
        }
    }

    private final class Auth implements ServerInterceptor {
        @Override
        public <Q, A> ServerCall.Listener<Q> interceptCall(
                ServerCall<Q, A> call, Metadata headers, ServerCallHandler<Q, A> next) {
            if (!verifier.matches(headers.get(TOKEN))) {
                call.close(Status.UNAUTHENTICATED, new Metadata());
                return new ServerCall.Listener<Q>() {};
            }
            return next.startCall(call, headers);
        }
    }

    @Override
    public void start() {
        try {
            server = ServerBuilder.forPort(port)
                    .executor(Executors.newVirtualThreadPerTaskExecutor())
                    .addService(ServerInterceptors.intercept(new Service(), new Auth()))
                    .build()
                    .start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override public void stop() { if (server != null) server.shutdown(); }
    @Override public boolean isRunning() { return server != null && !server.isShutdown(); }
}
