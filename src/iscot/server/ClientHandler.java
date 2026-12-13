package iscot.server;

import iscot.enums.Areas;
import iscot.enums.Category;
import iscot.event.Event;
import iscot.event.HighOrderLevelEvent;
import iscot.event.ReceptionConfirmationEvent;
import iscot.event.RegistrationEvent;
import iscot.event.SensorEvent;
import iscot.enums.Type;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Set;

public class ClientHandler extends Thread {
    private final Socket socket;
    private final IscoTServer server;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private Thread consumerThread;

    private String deviceId;
    private Type clientType;
    private Areas area;
    private Set<Category> subscricoes;

    // Inicializador precisa de uma socket e um server
    public ClientHandler(Socket socket, IscoTServer server) {
        this.socket = socket;
        this.server = server;
    }

    // Inicialmente conecta-se à socket e comuninca. Verifica-se se deu o cliente fechou a ligação normalmente ou se deu erro, removendo-o
    // caso necessário.
    @Override
    public void run() {
        try{
            doConnections(socket);
            serve();
        } catch (EOFException | InterruptedException e){

        } catch (IOException | ClassNotFoundException e){
            System.err.println("[Cliente Handler" + (deviceId != null ? " - " + deviceId : "") + "] Erro na ligação: " + e.getMessage());
        } finally {
            if (consumerThread != null) {
                consumerThread.interrupt();
            }
            if (deviceId != null) {
                server.removeClient(this);
            }
            closeResources();
        }
    }

    // Cria-se primeiro o ObjectOutputStream para a ordem ser inversa à do cliente, de modo a evitar bloqueio na inicialização das sockets
    private void doConnections(Socket socket) throws IOException{
        out = new ObjectOutputStream(socket.getOutputStream());
        in = new ObjectInputStream(socket.getInputStream());
    }

    // Função que trata da comunicação. Começa-se por tratar de receber o primeiro evento cliente. De seguid valida-se se o cliente é válido.
    // Cria-se um ID único para esse cliente e regista-se. Devolve-se o RegistrationEvente registado. Por fim, fica com a escuta ativa.
    private void serve() throws IOException, ClassNotFoundException, InterruptedException{
        Object primeiraMsg = in.readObject();
        if(!(primeiraMsg instanceof RegistrationEvent eventoCliente)){
            System.err.println("[Client Handler] - Ligação recusada: O objeto não é um RegistrationEvent.");
            return;
        }

        if (eventoCliente.getType() == null || eventoCliente.getArea() == null){
            System.err.println("[Client Handler] - Ligação recusada: O cliente não tem Type ou Area.");
            out.writeObject(null);
            out.flush();
            return;
        }

        this.clientType = eventoCliente.getType();
        this.area = eventoCliente.getArea();
        this.subscricoes = eventoCliente.getSubscricoes();
        this.deviceId = server.generateDeviceID(clientType.name());

        eventoCliente.setAssignedDeviceID(this.deviceId);
        server.registerClient(this);

        out.writeObject(eventoCliente);
        out.flush();

        // Fase 6
        /*
        while (true) {
            Object objeto = in.readObject();
            System.out.println("[" + deviceId + "] Evento Recebido: " + objeto);
            ArrayList<ClientHandler> dests = new ArrayList<>();
            if(objeto instanceof Event){
                dests = (ArrayList<ClientHandler>) server.eventHandler((Event) objeto, clientType);
            }
            if(dests != null){
                for(ClientHandler c : dests){
                    c.out.reset();
                    c.out.writeObject(objeto);
                }
            }
        }
        */

        // Fase 7
        if(clientType == Type.ACTUATOR || clientType == Type.DECIDER){
            consumerThread = new Thread(() -> {
                try{
                    while(!Thread.currentThread().isInterrupted()){
                        Event event = server.consume(this);
                        synchronized (out) {
                            out.reset();
                            out.writeObject(event);
                            out.flush();
                        }
                    }
                }catch(InterruptedException e){
                    Thread.currentThread().interrupt();
                } catch (IOException e) {
                    if(!socket.isClosed()){
                        System.err.println("[Client Handler - " + deviceId + "] Erro: " + e.getMessage());
                    }
                }
            });
            consumerThread.start();
        }

        while(!Thread.currentThread().isInterrupted()){
            Object objeto = in.readObject();
            if(objeto instanceof SensorEvent || objeto instanceof HighOrderLevelEvent){
                if(deviceId.equals(((Event) objeto).getDeviceID())){
                    if(clientType == Type.SENSOR){
                        System.out.println("[" + deviceId + " | " + ((Event) objeto).getArea() + "] Leitura recebida: " + ((Event) objeto));
                    }else if(clientType == Type.DECIDER){
                        System.out.println("[" + deviceId + " | " + ((Event) objeto).getArea() + "] Ordem enviada: " + ((Event) objeto));
                    }
                    server.addEvent(((Event) objeto));
                }else{
                    System.err.println("[" + deviceId +"] O evento não pertence a este cliente");
                }
            }
            //Fase 8
            else if(objeto instanceof ReceptionConfirmationEvent){
                if(deviceId.equals(((ReceptionConfirmationEvent) objeto).getDeviceID()) && clientType == Type.ACTUATOR){
                    boolean success = server.receptionHandler((ReceptionConfirmationEvent) objeto, this);
                    int timeout = 10;
                    int count = 0;
                    while(!success && count != timeout){
                        synchronized (out) {
                            out.reset();
                            out.writeObject(((ReceptionConfirmationEvent) objeto).getEvent());
                            out.flush();
                        }
                        Object evento = in.readObject();
                        if(evento instanceof ReceptionConfirmationEvent){
                            if(deviceId.equals(((ReceptionConfirmationEvent) evento).getDeviceID()) && clientType == Type.ACTUATOR){
                                success = server.receptionHandler((ReceptionConfirmationEvent) evento, this);
                            }
                        }
                        count++;
                    }
                    if(!success && count != 0){
                        server.receptionHandler(new ReceptionConfirmationEvent(getArea(), ((ReceptionConfirmationEvent) objeto).getEvent(), "TO"), this);
                    }
                }
            }
            else{
                System.err.println("[" + deviceId + "] Foi recebido um objeto que não pertence a este cliente.");
            }
        }
    }

    // Método resposável por fechar os recursos
    private void closeResources() {
        try{
            if(out != null) out.close();
            if(in != null) in.close();
            if(socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            System.err.println("[Client Handler] - Erro ao fechar os Recursos: " + e.getMessage());
        }
    }

    public String getDeviceId() { return deviceId; }
    public Type getClientType() { return clientType; }
    public Areas getArea() { return area; }
    public Set<Category> getSubscricoes (){
        return subscricoes;
    }
    public boolean subscribes(Event evento){
        return subscricoes.isEmpty() || subscricoes.contains(evento.getCategory());
    }
}
