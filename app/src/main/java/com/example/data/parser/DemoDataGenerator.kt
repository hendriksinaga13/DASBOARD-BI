package com.example.data.parser

import java.util.Locale
import kotlin.random.Random

object DemoDataGenerator {

    data class DemoBundle(
        val dmpFileName: String = "DMP_Master_Outlet_Demo.csv",
        val dmpContent: String,
        val lbpFileName: String = "LBP_Transaksi_3Periode_Demo.csv",
        val lbpContent: String
    )

    private data class SalesmanSeed(val name: String, val team: String, val rayon: String, val kab: String)
    private data class SkuSeed(
        val pcode: String,
        val product: String,
        val subbrand: String,
        val divisi: String,
        val kemasan: String,
        val cartonPrice: Int
    )
    private data class OutletSeed(
        val no: String,
        val name: String,
        val salesman: SalesmanSeed,
        val channel: String,
        val tipe: String,
        val kec: String,
        val active: Boolean
    )

    fun generate(): DemoBundle {
        val rng = Random(2452026)

        val salesmen = listOf(
            SalesmanSeed("Andi Pratama", "Team Retail A", "Rayon Utara", "Kota Medan"),
            SalesmanSeed("Budi Santoso", "Team Retail A", "Rayon Timur", "Deli Serdang"),
            SalesmanSeed("Citra Lestari", "Team Grosir", "Rayon Pusat", "Kota Medan"),
            SalesmanSeed("Dedi Kurniawan", "Team Retail B", "Rayon Selatan", "Serdang Bedagai"),
            SalesmanSeed("Eka Saputra", "Team Grosir", "Rayon Barat", "Kota Binjai"),
            SalesmanSeed("Fajar Hidayat", "Team Retail B", "Rayon Tenggara", "Tebing Tinggi")
        )

        val skus = listOf(
            SkuSeed("SKU-101", "Kopi Nusantara Gold 200g", "Nusantara Gold", "Beverage", "CAR/24", 432_000),
            SkuSeed("SKU-102", "Kopi Nusantara Drip 10x15g", "Nusantara Gold", "Beverage", "CAR/12", 288_000),
            SkuSeed("SKU-103", "Teh Melati Prima 25s", "Melati Prima", "Beverage", "CAR/48", 384_000),
            SkuSeed("SKU-201", "Wafer Cokelat Crispy 120g", "ChocoCrisp", "Biscuit & Snack", "CAR/24", 312_000),
            SkuSeed("SKU-202", "Biskuit Susu Marie 250g", "MarieRoyal", "Biscuit & Snack", "CAR/24", 360_000),
            SkuSeed("SKU-203", "Keripik Singkong Balado 90g", "KriukNusa", "Biscuit & Snack", "CAR/30", 270_000),
            SkuSeed("SKU-301", "Saus Sambal Ekstra Pedas 340ml", "PedasMantap", "Culinary", "CAR/24", 408_000),
            SkuSeed("SKU-302", "Kecap Manis Pilihan 600ml", "HitamManis", "Culinary", "CAR/12", 294_000),
            SkuSeed("SKU-401", "Sabun Cuci Piring Jeruk 750ml", "BersihKilat", "Home Care", "CAR/12", 246_000),
            SkuSeed("SKU-402", "Pewangi Pakaian Floral 900ml", "HarumSegar", "Home Care", "CAR/12", 264_000)
        )

        val channels = listOf("GT Retail", "Grosir", "Mini Market", "Semi Grosir")
        val tipes = listOf("Platinum", "Gold", "Silver", "Regular")
        val kecs = listOf("Medan Baru", "Sunggal", "Lubuk Pakam", "Binjai Kota", "Perbaungan", "Padang Hilir")

        val outlets = ArrayList<OutletSeed>(42)
        for (idx in 1..42) {
            val sm = salesmen[(idx - 1) % salesmen.size]
            val no = String.format(Locale.US, "OUT-%04d", idx)
            val prefix = when (idx % 4) {
                0 -> "UD"
                1 -> "Toko"
                2 -> "Grosir"
                else -> "Mart"
            }
            val active = idx % 7 != 0 // 6 DMP outlets deliberately left without transactions ("Belum Transaksi")
            outlets.add(
                OutletSeed(
                    no = no,
                    name = "$prefix Makmur Jaya $idx",
                    salesman = sm,
                    channel = channels[idx % channels.size],
                    tipe = tipes[idx % tipes.size],
                    kec = kecs[idx % kecs.size],
                    active = active
                )
            )
        }

        val dmpSb = StringBuilder()
        dmpSb.append("No Outlet|Nama Outlet|Rayon|Kabupaten|Kecamatan|NAMACLASS|Channel|Salesman|Sales Team|Kredit Limit\n")
        for (o in outlets) {
            dmpSb.append(
                "${o.no}|${o.name}|${o.salesman.rayon}|${o.salesman.kab}|${o.kec}|${o.tipe}|${o.channel}|${o.salesman.name}|${o.salesman.team}|15000000\n"
            )
        }

        val lbpSb = StringBuilder()
        lbpSb.append(
            "Tanggal Faktur|No Faktur|TRANSTYPE|Salesman|Sales Team|Rayon|No Outlet|Nama Outlet|Tipe Outlet|Pcode|Nama Produk|Kemasan|SubbrandName|Divisi|QtyPCS|Amount|Total|Channel|Kabupaten|Kecamatan|Week|Periode\n"
        )

        val periods = listOf(
            Triple(9, "2026-09", 36),
            Triple(10, "2026-10", 40),
            Triple(11, "2026-11", 44)
        )

        var invCounter = 1000
        for ((pNum, ym, baseWeek) in periods) {
            val priceMultiplier = when (pNum) {
                9 -> 0.97
                10 -> 1.00
                else -> 1.04
            }
            val volBoost = when (pNum) {
                9 -> 0
                10 -> 1
                else -> 2
            }

            for (day in 1..26) {
                if (day % 7 == 0) continue // Minggu libur
                val dayIso = String.format(Locale.US, "%s-%02d", ym, day)
                val weekNum = baseWeek + ((day - 1) / 7)
                val dailyOutlets = outlets.filter { it.active }.shuffled(rng).take(11)

                for (out in dailyOutlets) {
                    invCounter++
                    val invNo = "INV-$pNum-$invCounter"
                    val itemCount = rng.nextInt(2, 5)
                    val chosenSkus = skus.shuffled(rng).take(itemCount)

                    for (sku in chosenSkus) {
                        val factor = sku.kemasan.substringAfter("CAR/").toInt()
                        val cartons = rng.nextInt(1, 5) + volBoost
                        val qtyPcs = cartons * factor
                        val gross = (cartons * sku.cartonPrice * priceMultiplier).toLong()
                        val isReturn = rng.nextInt(100) < 4 // ~4% return lines
                        val tt = if (isReturn) "R" else "F"
                        val finalInv = if (isReturn) "RET-$pNum-$invCounter" else invNo

                        lbpSb.append(
                            "$dayIso|$finalInv|$tt|${out.salesman.name}|${out.salesman.team}|${out.salesman.rayon}|" +
                                "${out.no}|${out.name}|${out.tipe}|${sku.pcode}|${sku.product}|${sku.kemasan}|" +
                                "${sku.subbrand}|${sku.divisi}|$qtyPcs|$gross|$gross|${out.channel}|${out.salesman.kab}|${out.kec}|W$weekNum|$pNum\n"
                        )
                    }
                }
            }
        }

        return DemoBundle(
            dmpContent = dmpSb.toString(),
            lbpContent = lbpSb.toString()
        )
    }
}
