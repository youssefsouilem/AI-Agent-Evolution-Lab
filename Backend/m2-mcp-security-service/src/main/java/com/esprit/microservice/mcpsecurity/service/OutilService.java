package com.esprit.microservice.mcpsecurity.service;

import com.esprit.microservice.mcpsecurity.dto.Dtos.OutilResponse;
import com.esprit.microservice.mcpsecurity.entity.OutilMCP;
import com.esprit.microservice.mcpsecurity.exception.ApiException;
import com.esprit.microservice.mcpsecurity.repository.OutilMcpRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutilService {

    private final OutilMcpRepository outils;
    private final PermissionService permissions;

    public OutilService(OutilMcpRepository outils, PermissionService permissions) {
        this.outils = outils;
        this.permissions = permissions;
    }

    /** Catalogue. Avec agentId, chaque outil indique si l'administrateur a autorisé cet agent. */
    @Transactional(readOnly = true)
    public List<OutilResponse> list(String agentId) {
        return outils.findAll().stream()
                .map(o -> toResponse(o, agentId == null ? null : permissions.agentAllowed(o.getId(), agentId)))
                .toList();
    }

    @Transactional(readOnly = true)
    public OutilResponse get(Long id) {
        return toResponse(find(id), null);
    }

    @Transactional
    public OutilResponse setActif(Long id, boolean actif) {
        OutilMCP outil = find(id);
        outil.setActif(actif);
        return toResponse(outils.save(outil), null);
    }

    private OutilMCP find(Long id) {
        return outils.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Outil introuvable : " + id));
    }

    private OutilResponse toResponse(OutilMCP o, Boolean autorise) {
        return OutilResponse.of(o, autorise);
    }
}
