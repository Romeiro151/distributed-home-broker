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
    private final Type tipoConsumidor;
    private final BlockingQueue<Event> queue;

    private Event eventoAtual;
    private final List<ClientHandler> clientesEventoAtual = new ArrayList<>();
    private final List<ClientHandler> clientesAAguardarConfirmacao = new ArrayList<>();
    private ModifiedCountDownLatch mcdl;

    public Topic(String nome, Type tipoConsumidor, int capacidade){
        this.nome = nome;
        this.tipoConsumidor = tipoConsumidor;
        this.queue = new BlockingQueue<>(capacidade);
    }

    public String getNome(){
        return nome; 
    }
    
    public Type getTipoConsumidor(){ 
        return tipoConsumidor; 
    }

    public void addEvent(Event evento) throws InterruptedException {
        queue.put(evento);
    }

    public Event proximoEvento() throws InterruptedException {
        return queue.take();
    }

    public synchronized void iniciar(Event evento, List<ClientHandler> destinatarios, ModifiedCountDownLatch latch){
        this.eventoAtual = evento;
        this.mcdl = latch;
        clientesEventoAtual.clear();
        clientesEventoAtual.addAll(destinatarios);
        clientesAAguardarConfirmacao.clear();
        if (tipoConsumidor == Type.ACTUATOR) {
            clientesAAguardarConfirmacao.addAll(destinatarios);
        }
        notifyAll();
    }

    public synchronized void terminar(){
        eventoAtual = null;
        mcdl = null;
        clientesEventoAtual.clear();
        clientesAAguardarConfirmacao.clear();
    }

    public synchronized Event consume(ClientHandler client) throws InterruptedException {
        while (!clientesEventoAtual.contains(client)){
            wait();
        }
        clientesEventoAtual.remove(client);
        Event evento = eventoAtual;

        // Decisores: o consumo conta logo. Atuadores: só contam quando chega a confirmação.
        if(tipoConsumidor != Type.ACTUATOR){
            mcdl.countdown();
        }
        return evento;
    }

    public synchronized boolean confirm(ClientHandler client, Event eventoConfirmado){
        if(!isEventoAtual(eventoConfirmado)){
            return false;
        }
        if (clientesAAguardarConfirmacao.remove(client)){
            mcdl.countdown();
        }
        return true;
    }

    public synchronized void removeClient(ClientHandler client){
        boolean pendente;
        if(tipoConsumidor == Type.ACTUATOR){
            pendente = clientesAAguardarConfirmacao.remove(client);
            clientesEventoAtual.remove(client);
        } 
        else{
            pendente = clientesEventoAtual.remove(client);
        }
        if(pendente && mcdl != null){
            mcdl.countdown();
        }
    }

    public synchronized boolean isEventoAtual(Event evento){
        return eventoAtual != null && evento != null
                && eventoAtual.getClass() == evento.getClass()
                && Objects.equals(eventoAtual.getDeviceID(), evento.getDeviceID())
                && Objects.equals(eventoAtual.getTimestamp(), evento.getTimestamp());
    }
}
