package com.orbytum.api.service;

import com.orbytum.api.models.entity.Documento;
import com.orbytum.api.models.enums.StorageProvider;

public record ArquivoArmazenado(
        StorageProvider provedor,
        String chave,
        String url,
        String nomeArquivo,
        String contentType,
        long tamanho,
        Documento documento
) {
}
