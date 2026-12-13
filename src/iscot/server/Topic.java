package iscot.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import iscot.BlockingQueue;
import iscot.ModifiedCountDownLatch;
import iscot.enums.Type;
import iscot.event.Event;

public class Topic {
    private final String nome;
    private final Type consumidor;
    private final BlockingQueue<Event> eventos;
    private Event eventoAtual;
    private final List<ClientHandler> clientesEventoAtual = new ArrayList<>();
    private final List<ClientHandler> clientesAAguardarConfirmacao = new ArrayList<>();
    private ModifiedCountDownLatch mcdl;

    public Topic(String nome, Type consumidor, int capacidade) {
        this.nome = nome;
        this.consumidor = consumidor;
        this.eventos = new BlockingQueue<>(capacidade);
    }

    public String getNome() { return nome; }
    public Type getTipoConsumidor() { return consumidor; }

    public void publish(Event evento) throws InterruptedException {
        eventos.put(evento);
    }

    public Event next() throws InterruptedException {
        return eventos.take();
    }

    public synchronized void start(Event evento, List<ClientHandler> clientes, ModifiedCountDownLatch latch) {
        this.eventoAtual = evento;
        this.mcdl = latch;
        clientesEventoAtual.clear();
        clientesEventoAtual.addAll(clientes);
        clientesAAguardarConfirmacao.clear();
        if (consumidor == Type.ACTUATOR) {
            clientesAAguardarConfirmacao.addAll(clientes);
        }
        notifyAll();
    }

    public synchronized void finish() {
        eventoAtual = null;
        mcdl = null;
        clientesEventoAtual.clear();
        clientesAAguardarConfirmacao.clear();
    }

    public synchronized Event consume(ClientHandler client) throws InterruptedException {
        while (!clientesEventoAtual.contains(client)) {
            wait();
        }
        clientesEventoAtual.remove(client);
        Event evento = eventoAtual;

        if (consumidor != Type.ACTUATOR) {
            mcdl.countdown();
        }
        return evento;
    }

    public synchronized boolean confirm(ClientHandler client, Event eventoConfirmado) {
        if (!isCurrentEvent(eventoConfirmado)) {
            return false;
        }
        if (clientesAAguardarConfirmacao.remove(client)) {
            mcdl.countdown();
        }
        return true;
    }

    public synchronized void removeClient(ClientHandler client) {
        boolean pendente;
        if (consumidor == Type.ACTUATOR) {
            pendente = clientesAAguardarConfirmacao.remove(client);
            clientesEventoAtual.remove(client);
        } else {
            pendente = clientesEventoAtual.remove(client);
        }
        if (pendente && mcdl != null) {
            mcdl.countdown();
        }
    }

    public synchronized boolean isCurrentEvent(Event evento) {
        return eventoAtual != null && evento != null
                && eventoAtual.getClass() == evento.getClass()
                && Objects.equals(eventoAtual.getDeviceID(), evento.getDeviceID())
                && Objects.equals(eventoAtual.getTimestamp(), evento.getTimestamp());
    }
}
