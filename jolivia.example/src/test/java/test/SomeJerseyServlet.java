package test;

import java.io.IOException;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;

import org.dyndns.jkiddo.service.dacp.client.ITouchRemoteResource;


@Path("/")
@Singleton
public class SomeJerseyServlet implements ITouchRemoteResource {

    private final ITouchRemoteResource touchRemoteResource;

    @Inject
    public SomeJerseyServlet(ITouchRemoteResource touchRemoteResource) {
        this.touchRemoteResource = touchRemoteResource;
    }

    @Override
    @GET
    @Path("pair")
    public Response pair(@Context HttpServletRequest httpServletRequest, @Context HttpServletResponse httpServletResponse, @QueryParam("pairingcode") String pairingcode, @QueryParam("servicename") String servicename) throws IOException {
        return this.touchRemoteResource.pair(httpServletRequest, httpServletResponse, pairingcode, servicename);
    }


}
