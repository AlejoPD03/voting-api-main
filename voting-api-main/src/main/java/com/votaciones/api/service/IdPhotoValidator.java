package com.votaciones.api.service;

import com.votaciones.api.exception.BusinessRuleException;
import org.springframework.stereotype.Component;

import java.util.Base64;

@Component
public class IdPhotoValidator {

    private static final int MAX_BYTES = 2 * 1024 * 1024; // 2 MB

    public String validateAndNormalize(String dataUrl) {
        if (dataUrl == null || dataUrl.isBlank()) {
            throw new BusinessRuleException("La foto de la cedula es obligatoria");
        }

        String trimmed = dataUrl.trim();
        int commaIndex = trimmed.indexOf(',');
        if (!trimmed.startsWith("data:") || commaIndex < 0) {
            throw new BusinessRuleException("Formato de imagen invalido. Sube una imagen JPG, PNG o WEBP.");
        }

        String header = trimmed.substring(5, commaIndex).toLowerCase();
        String base64Part = trimmed.substring(commaIndex + 1).replaceAll("\\s+", "");

        String mimeType;
        if (header.equals("image/jpeg;base64") || header.equals("image/jpg;base64")) {
            mimeType = "image/jpeg";
        } else if (header.equals("image/png;base64")) {
            mimeType = "image/png";
        } else if (header.equals("image/webp;base64")) {
            mimeType = "image/webp";
        } else {
            throw new BusinessRuleException("Solo se permiten imagenes en formato JPG, PNG o WEBP.");
        }

        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64Part);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("La imagen enviada esta danada o no es Base64 valido.");
        }

        if (bytes.length == 0) {
            throw new BusinessRuleException("La foto de la cedula esta vacia.");
        }

        if (bytes.length > MAX_BYTES) {
            throw new BusinessRuleException("La foto de la cedula supera el tamano maximo permitido de 2 MB.");
        }

        if (!matchesMagicBytes(mimeType, bytes)) {
            throw new BusinessRuleException(
                    "El contenido del archivo no corresponde a una imagen valida (" + mimeType + ").");
        }

        return "data:" + mimeType + ";base64," + base64Part;
    }

    private boolean matchesMagicBytes(String mimeType, byte[] bytes) {
        if ("image/jpeg".equals(mimeType)) {
            return bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;
        }
        if ("image/png".equals(mimeType)) {
            return bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 0x50
                    && bytes[2] == 0x4E
                    && bytes[3] == 0x47
                    && bytes[4] == 0x0D
                    && bytes[5] == 0x0A
                    && bytes[6] == 0x1A
                    && bytes[7] == 0x0A;
        }
        if ("image/webp".equals(mimeType)) {
            return bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
        return false;
    }
}