package pt.tecnico.ChainOfProduct.groupserver.dto;

/**
 * Generic success/error response DTO.
 */
public class MessageResponseDTO {
    
    private String message;
    
    public MessageResponseDTO() {}
    
    public MessageResponseDTO(String message) {
        this.message = message;
    }
    
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
