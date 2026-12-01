import static org.jocl.CL.*;

import org.jocl.*;

final class ParallelGPU implements AutoCloseable {

    private static final String KERNEL = """
        inline int letra(uchar c) { return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'); }
        inline uchar minuscula(uchar c) { return (c >= 'A' && c <= 'Z') ? (uchar)(c + 32) : c; }

        __kernel void contarPalavra(__global const uchar* texto,
                                    __global const uchar* palavra,
                                    const int n, const int tam, const int chunk,
                                    __global int* parciais) {
            int gid = get_global_id(0);
            int ini = gid * chunk;
            int fim = min(ini + chunk, n);
            int cont = 0;
            for (int i = ini; i < fim; i++) {
                if (!letra(texto[i])) continue;
                if (i > 0 && letra(texto[i - 1])) continue;       // não é início de palavra
                if (i + tam > n) continue;
                int k = 0;
                while (k < tam && minuscula(texto[i + k]) == palavra[k]) k++;
                if (k == tam && (i + tam == n || !letra(texto[i + tam]))) cont++;
            }
            parciais[gid] = cont;
        }
        """;

    final String descricao;
    final double inicializacaoMs;
    final boolean ehGpu;

    private final cl_context contexto;
    private final cl_command_queue fila;
    private final cl_program programa;
    private final cl_kernel kernel;

    @SuppressWarnings("deprecation")
    ParallelGPU() {
        long t0 = System.nanoTime();
        setExceptionsEnabled(true);

        int[] np = new int[1];
        clGetPlatformIDs(0, null, np);
        if (np[0] == 0) throw new IllegalStateException("Nenhuma plataforma OpenCL encontrada (instale o driver da GPU).");
        cl_platform_id[] plats = new cl_platform_id[np[0]];
        clGetPlatformIDs(plats.length, plats, null);

        cl_platform_id plat = null;
        cl_device_id dev = null;
        boolean gpu = false;
        busca:
        for (long tipo : new long[] { CL_DEVICE_TYPE_GPU, CL_DEVICE_TYPE_ALL }) {
            for (cl_platform_id p : plats) {
                int[] nd = new int[1];
                try {
                    clGetDeviceIDs(p, tipo, 0, null, nd);
                } catch (CLException e) {
                    continue;
                }
                if (nd[0] > 0) {
                    cl_device_id[] ds = new cl_device_id[nd[0]];
                    clGetDeviceIDs(p, tipo, ds.length, ds, null);
                    plat = p; dev = ds[0]; gpu = (tipo == CL_DEVICE_TYPE_GPU);
                    break busca;
                }
            }
        }
        if (dev == null) throw new IllegalStateException("Nenhum dispositivo OpenCL encontrado.");
        ehGpu = gpu;
        descricao = texto(dev, CL_DEVICE_NAME) + (gpu ? " (GPU)" : " (dispositivo OpenCL que NAO e GPU)");

        cl_context_properties props = new cl_context_properties();
        props.addProperty(CL_CONTEXT_PLATFORM, plat);
        contexto = clCreateContext(props, 1, new cl_device_id[] { dev }, null, null, null);
        fila = clCreateCommandQueue(contexto, dev, 0, null);
        programa = clCreateProgramWithSource(contexto, 1, new String[] { KERNEL }, null, null);
        try {
            clBuildProgram(programa, 0, null, null, null, null);
        } catch (CLException e) {
            long[] sz = new long[1];
            clGetProgramBuildInfo(programa, dev, CL_PROGRAM_BUILD_LOG, 0, null, sz);
            byte[] log = new byte[(int) sz[0]];
            clGetProgramBuildInfo(programa, dev, CL_PROGRAM_BUILD_LOG, log.length, Pointer.to(log), null);
            throw new IllegalStateException("Erro ao compilar o kernel OpenCL:\n" + new String(log), e);
        }
        kernel = clCreateKernel(programa, "contarPalavra", null);
        inicializacaoMs = (System.nanoTime() - t0) / 1e6;
    }

    private static String texto(cl_device_id d, int param) {
        long[] sz = new long[1];
        clGetDeviceInfo(d, param, 0, null, sz);
        byte[] buf = new byte[(int) sz[0]];
        clGetDeviceInfo(d, param, buf.length, Pointer.to(buf), null);
        return new String(buf, 0, Math.max(0, buf.length - 1)).trim();
    }

    Resultado contar(byte[] texto, byte[] w, int chunk) {
        long t0 = System.nanoTime();
        int n = texto.length;
        int itens = (n + chunk - 1) / chunk;
        int[] parciais = new int[itens];

        cl_mem mTexto = clCreateBuffer(contexto, CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                n, Pointer.to(texto), null);
        cl_mem mPal = clCreateBuffer(contexto, CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                w.length, Pointer.to(w), null);
        cl_mem mPar = clCreateBuffer(contexto, CL_MEM_WRITE_ONLY, 4L * itens, null, null);
        try {
            clSetKernelArg(kernel, 0, Sizeof.cl_mem, Pointer.to(mTexto));
            clSetKernelArg(kernel, 1, Sizeof.cl_mem, Pointer.to(mPal));
            clSetKernelArg(kernel, 2, Sizeof.cl_int, Pointer.to(new int[] { n }));
            clSetKernelArg(kernel, 3, Sizeof.cl_int, Pointer.to(new int[] { w.length }));
            clSetKernelArg(kernel, 4, Sizeof.cl_int, Pointer.to(new int[] { chunk }));
            clSetKernelArg(kernel, 5, Sizeof.cl_mem, Pointer.to(mPar));
            clEnqueueNDRangeKernel(fila, kernel, 1, null, new long[] { itens }, null, 0, null, null);
            clEnqueueReadBuffer(fila, mPar, CL_TRUE, 0, 4L * itens, Pointer.to(parciais), 0, null, null);
        } finally {
            clReleaseMemObject(mTexto);
            clReleaseMemObject(mPal);
            clReleaseMemObject(mPar);
        }
        long total = 0;
        for (int p : parciais) total += p;
        return new Resultado(total, (System.nanoTime() - t0) / 1e6);
    }

    @Override
    public void close() {
        clReleaseKernel(kernel);
        clReleaseProgram(programa);
        clReleaseCommandQueue(fila);
        clReleaseContext(contexto);
    }
}
