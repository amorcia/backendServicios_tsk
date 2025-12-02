package com.proyecto.backend.servicios;

import com.proyecto.backend.dtos.UsuarioApiDTO;
import com.proyecto.backend.dtos.UsuarioActualizarDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@Service
public class ApiDatosCliente {

    private final RestTemplate restTemplate;
    private final String urlBase;

    public ApiDatosCliente(@Value("${api.datos.url}") String urlBase) {
        this.restTemplate = new RestTemplate();
        this.urlBase = urlBase;
    }

    public UsuarioApiDTO obtenerUsuarioPorEmail(String email) {
        String url = UriComponentsBuilder
                .fromHttpUrl(urlBase + "/usuarios/email")
                .queryParam("email", email)
                .toUriString();
        System.out.println("=== API CLIENT: Calling URL: " + url);
        try {
            ResponseEntity<UsuarioApiDTO> resp = restTemplate.exchange(url, HttpMethod.GET, null, UsuarioApiDTO.class);
            System.out.println("=== API CLIENT: Response status: " + resp.getStatusCode());
            System.out.println("=== API CLIENT: Response body: " + resp.getBody());
            UsuarioApiDTO user = resp.getBody();
            if (user != null) {
                System.out.println("=== API CLIENT: User email: " + user.getEmail());
                System.out.println("=== API CLIENT: User password (first 20 chars): " + (user.getPassword() != null
                        ? user.getPassword().substring(0, Math.min(20, user.getPassword().length()))
                        : "null"));
            }
            return user;
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound ex) {
            System.out.println("=== API CLIENT: 404 Not Found");
            return null;
        } catch (Exception ex) {
            System.out.println("=== API CLIENT: Exception: " + ex.getClass().getName() + ": " + ex.getMessage());
            ex.printStackTrace();
            return null;
        }
    }

    public List<UsuarioApiDTO> listarUsuarios() {
        String url = urlBase + "/usuarios";
        ResponseEntity<List<UsuarioApiDTO>> resp = restTemplate.exchange(
                url, HttpMethod.GET, null, new ParameterizedTypeReference<List<UsuarioApiDTO>>() {
                });
        return resp.getBody();
    }

    public UsuarioApiDTO crearUsuario(UsuarioActualizarDTO nuevoUsuario) {
        String url = urlBase + "/usuarios";
        HttpEntity<UsuarioActualizarDTO> cuerpo = new HttpEntity<>(nuevoUsuario, defaultHeaders());
        ResponseEntity<UsuarioApiDTO> resp = restTemplate.exchange(url, HttpMethod.POST, cuerpo, UsuarioApiDTO.class);
        return resp.getBody();
    }

    public UsuarioApiDTO actualizarUsuarioPorEmail(String email, UsuarioActualizarDTO actualizarDTO) {
        String url = UriComponentsBuilder
                .fromHttpUrl(urlBase + "/usuarios/email")
                .queryParam("email", email)
                .toUriString();
        try {
            HttpEntity<UsuarioActualizarDTO> cuerpo = new HttpEntity<>(actualizarDTO, defaultHeaders());
            ResponseEntity<UsuarioApiDTO> resp = restTemplate.exchange(url, HttpMethod.PUT, cuerpo,
                    UsuarioApiDTO.class);
            return resp.getBody();
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound ex) {
            return null;
        }
    }

    public void eliminarUsuarioPorEmail(String email) {
        String url = UriComponentsBuilder
                .fromHttpUrl(urlBase + "/usuarios/email")
                .queryParam("email", email)
                .toUriString();
        restTemplate.exchange(url, HttpMethod.DELETE, null, Void.class);
    }

    private HttpHeaders defaultHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
