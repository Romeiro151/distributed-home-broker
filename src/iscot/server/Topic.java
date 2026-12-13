package iscot.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import iscot.BlockingQueue;
import iscot.ModifiedCountDownLatch;
import iscot.enums.Type;
import iscot.event.Event;

// Um tópico do broker: tem a sua própria fila bloqueante e o estado do evento que está
// à cabeça (a ser consumido). Todo o estado é protegido pelo monitor do próprio tópico,
// para que tópicos diferentes não disputem o mesmo lock.
public class Topic {

    private final String nome;
    private final Type tipoConsumidor;                      // DECIDER (Sensor) ou ACTUATOR (Highlevel)
    private final BlockingQueue<Event> queue;

    // Estado do evento atual (só válido entre iniciar() e terminar())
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

    // Produtor (ClientHandler do sensor/decisor). Bloqueia se a fila estiver cheia.
    public void addEvent(Event evento) throws InterruptedException {
        queue.put(evento);
    }

    // Thread do tópico. Bloqueia se a fila estiver vazia.
    public Event proximoEvento() throws InterruptedException {
        return queue.take();
    }

    // Torna o evento consumível pelos destinatários e acorda os consumidores à espera.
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

    // O evento à cabeça é considerado consumido (todos confirmaram ou passou o timeout).
    public synchronized void terminar(){
        eventoAtual = null;
        mcdl = null;
        clientesEventoAtual.clear();
        clientesAAguardarConfirmacao.clear();
    }

    // Consumidor (thread de envio do ClientHandler): espera até haver um evento para este cliente.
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

    // Confirmação (OK ou timeout) de um atuador. Devolve false se a confirmação não diz
    // respeito ao evento atual (ACK atrasado de um evento que já saiu da fila).
    public synchronized boolean confirm(ClientHandler client, Event eventoConfirmado){
        if(!isEventoAtual(eventoConfirmado)){
            return false;
        }
        if (clientesAAguardarConfirmacao.remove(client)){
            mcdl.countdown();
        }
        return true;
    }

    // Um cliente desligou-se: se o servidor ainda estava à espera dele, conta-o como consumido
    // para o tópico não ficar parado até ao timeout.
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

    // Os eventos chegam serializados, por isso não se pode comparar por referência.
    // Um evento é identificado pela classe, pelo dispositivo que o emitiu e pelo timestamp.
    public synchronized boolean isEventoAtual(Event evento){
        return eventoAtual != null && evento != null
                && eventoAtual.getClass() == evento.getClass()
                && Objects.equals(eventoAtual.getDeviceID(), evento.getDeviceID())
                && Objects.equals(eventoAtual.getTimestamp(), evento.getTimestamp());
    }
}
