package id.pantau.cctv;

/** Satu kamera CCTV publik. Kunci unik = url (dipakai untuk nama custom & pin Beranda). */
public class Cam {
    public String name;    // nama asli dari sumber
    public String area;    // daerah / kota
    public String source;  // pengelola / sumber
    public String url;     // url stream / halaman
    public String type;    // "hls" | "hlsweb" | "web" | "img"
    public boolean custom; // ditambahkan sendiri oleh pengguna
    public double lat;     // koordinat lokasi (0 = belum diketahui)
    public double lng;

    public Cam(String name, String area, String source, String url, String type, boolean custom) {
        this.name = name;
        this.area = area;
        this.source = source;
        this.url = url;
        this.type = type;
        this.custom = custom;
    }

    /** Tetapkan koordinat lokasi; kembalikan this agar bisa dirangkai. */
    public Cam at(double lat, double lng) {
        this.lat = lat;
        this.lng = lng;
        return this;
    }
}
