package test;

import java.io.IOException;

import javax.inject.Inject;
import javax.inject.Singleton;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.Response;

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
