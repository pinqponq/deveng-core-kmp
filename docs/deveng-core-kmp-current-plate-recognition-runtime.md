# Deveng Core KMP Mevcut Plaka Okuma Çalışma Zamanı

> Durum: 30 Aralık 2026 itibarıyla kaynak kodundaki akış
>
> Kapsam: `deveng-plate-recognition` modülü ve `deveng-core` içindeki kamera kare altyapısı. Yalnızca Android.

Kısa bir genel bakış için [pipeline özetine](./deveng-core-kmp-plate-recognition-pipeline.md), kurulum için [README](../README.MD#plate-recognition-deveng-plate-recognition) bölümüne bakın.

## 1. Kısa cevap

Uygulama iki ONNX model dosyası verir, modül canlı kameradan doğrulanmış plaka sonucu döndürür:

```kotlin
val handle = controller.registerPlateRecognition(
    modelManager = modelManager,
    onPlateRecognized = { result ->
        // result.plate, result.confidence, result.fullFrame?.bitmap
    },
    onError = { error -> /* bir kare okunamadı, sonraki kareler analiz edilmeye devam eder */ },
)

// İş bittiğinde yalnızca bu kaydı kapatır.
handle.close()
```

`registerPlateRecognition` kamera önizlemesini kapatmaz, ekran değiştirmez, API çağrısı veya kayıt yapmaz. Bu kararlar uygulamanındır.

## 2. Modüller

| Modül | İçerik |
| --- | --- |
| `deveng-core` | CameraX bağlantısı, kare sahipliği, analiz sıklığı. Plaka modelini bilmez. |
| `deveng-plate-recognition` | Detector, OCR, doğrulama, model yöneticisi ve ONNX Runtime bağımlılığı. |

Plaka okuma ayrı modüldedir, çünkü ONNX Runtime uygulamaya işlemci mimarisi başına 23–38 MB native kod ekler. Modülü eklemeyen uygulama bu maliyeti taşımaz.

```text
Uygulama: iki ONNX File + ayarlar + callback'ler
        |
        v
CameraController.registerPlateRecognition(...)      deveng-plate-recognition
        |
        v
CameraController.registerFrameAnalyzer(...)         deveng-core
        |
        v
CameraFrameAnalyzerAdapter -> PlateRecognitionAnalyzer
  NanoDet -> kaynak kare kutusu -> kalite kapısı -> OCR -> doğrulama
        |
        v
PlateRecognitionResult(plate, confidence, fullFrame)
```

## 3. Girişler ve yaşam döngüsü

### 3.1 Model yöneticisi ile (önerilen)

`PlateRecognitionModelManager` modelleri arka planda açar ve birer boş çıkarımla ısıtır. Durumunu `state` ile yayınlar: `Idle`, `Loading`, `Warming`, `Ready`, `Failed`, `Closed`. Yöneticiyi kamera ekranından uzun yaşayan bir ViewModel'de, örneğin activity'ninkinde tutun; ekran kapanıp açılırken modeller yüklü kalır.

| Çağrı | Davranış |
| --- | --- |
| `prepareModels(spec)` | Hemen döner. Yüklenmekte veya hazır olan aynı `spec` için bir şey yapmaz. |
| Başka bir `spec` ile `prepareModels` | Eski modelleri bırakır, sonra yenileri yükler. Açık bir kayıt varsa veya başka modeller hâlâ yükleniyorsa `IllegalStateException` fırlatır. Bu yüzden önce her kayıtta `closeAndAwait()` çağırın; yalnız `close()` sonrasında son çıkarım eski modelleri kullanıyor olabilir. |
| `Failed` durumunda `prepareModels` | Aynı `spec` ile yeniden dener. |
| `waitUntilReady()` | Modeller hazır olana kadar bekler. Yükleme hatasını veya yöneticinin kapandığını hata olarak bildirir. |
| `close()` | Süren çıkarımın bitmesini bekler, sonra modelleri bırakır. Açık kayıtlar sonuç üretmeyi bırakır. Kapanan yönetici yeniden kullanılamaz. |

Kayıtta ayar verilmezse `PlateRecognitionModelSpec.config` içindeki ayarlar geçerlidir. Kayda ayrı ayar verilirse eşikler ve doğrulama kuralları o kayıttan alınır. Execution provider ve iş parçacığı sayıları modeller yüklenirken sabitlendiği için hazırlıktakiyle aynı olmalıdır; farklıysa kayıt `IllegalArgumentException` fırlatır. Release politikası `MANUAL` olmalıdır.

### 3.2 Doğrudan model dosyaları ile

`registerPlateRecognition(detectorModelFile, ocrModelFile, ...)` modelleri çağrı sırasında ana iş parçacığında açar; ekran bu sürede donar. Modeller kayıtla birlikte bırakılır. `AFTER_SUCCESS` politikası, kaydı ilk sonuç teslim edildikten sonra kendiliğinden kapatır ve `lockAfterSuccessfulRead = true` gerektirir.

### 3.3 İş parçacıkları

- Kayıt ana iş parçacığında yapılır, aksi halde `IllegalStateException` fırlar.
- `onPlateRecognized` ve `onError` arka plan iş parçacığında çağrılır.
- `PlateRecognitionHandle.close()` her iş parçacığından çağrılabilir ve beklemez. O anda teslim edilmekte olan bir sonuç veya hata yine de ulaşabilir; sonrakiler teslim edilmez.
- `closeAndAwait()` son çıkarımın bitmesini ve kaydın modelleri bırakmasını bekler. Dönüşünden sonra hiçbir callback gelmez.

## 4. Kare kabulü (`deveng-core`)

`CameraFrameAnalyzerAdapter`, `suspend` analizörü CameraX callback'ine bağlar.

| Davranış | Neden var? |
| --- | --- |
| `KEEP_ONLY_LATEST` ve tek kare kilidi | Analiz yavaşken eski kareler birikmez. |
| `analyzeEveryNthFrame`, `minAnalysisIntervalMs` | Analiz sıklığını uygulama belirler. |
| `releaseAfterRead()` | Kare, pikselleri kopyalanır kopyalanmaz kameraya geri verilir. |
| `debugLogTag` | İsteğe bağlı olarak kare sürelerini Logcat'e yazar. Sonucu değiştirmez. |

Bir kamerada bütün analizörler tek `ImageAnalysis` kullanır, bu yüzden aynı görüntü biçimini istemelidir. Plaka okuma `RGBA_8888`, QR okuyucu `YUV_420_888` kullanır. İkisi aynı kamerada birlikte çalışmaz; ikinci kayıt `IllegalStateException` fırlatır. `QrScannerPlugin` ikinci eklenirse hatayı Logcat'e yazar ve taramaz, plaka okuma sürer.

Yalnızca QR okuyucu gibi bir `ImageAnalysis.Analyzer` kayıtlıysa kare boyutunu CameraX seçer ve kareler ana iş parçacığında gelir. Önizleme oranı ve arka plan iş parçacığı yalnız `registerFrameAnalyzer` ile kaydedilen analizörler için kullanılır. Hiç analizör yoksa kare analizi kurulmaz.

Açık kameraya sonradan eklenen analiz, kameranın o anki seçicisiyle bağlanır. Üretici uzantısı (örneğin HDR) analizi reddederse kamera uzantısız yeniden açılır.

## 5. Tanıma akışı

`PlateRecognitionAnalyzer` adımları sıraya koyar:

1. **Tespit:** `NanoDetDetector` karedeki en yüksek güvenli kutuyu bulur. Eşiği kendisi uygulamaz.
2. **Koordinat eşleme:** `FrameCoordinateMapper` kutuyu detector girdisinden kamera karesine taşır.
3. **Kalite kapısı:** `PlateQualityGate` düşük güvenli veya çok küçük kutuyu OCR'dan önce eler. Telefon dik tutulduğunda plaka kamera karesinde yan durur; en ve boy, plakanın okunduğu yöne göre ölçülür.
4. **Okuma:** `FastPlateOcr` plaka bölgesini kopyalar, kamera açısına göre döndürür ve metni okur. Tam karenin bir kopyasını da saklar.
5. **Doğrulama:** `PlateResultValidator` son geçerli okumalar arasında yeterli eşleşme arar.

`PlateRecognitionEngines` iki modelin sahibidir. ONNX Runtime, çalışırken kapatılan bir oturumu korumaz; bu sınıftaki kilitler `close()` çağrısını süren çıkarımın bitmesine kadar bekletir. Kapanmadan sonra gelen çağrılar `null` döner.

## 6. Model sözleşmeleri

`OnnxModelRunner` oturumu, tensörleri ve yeniden kullanılan buffer'ları tutar. Girdi ve çıktının adını ve boyutunu modelden okur; değişken batch boyutu bir kabul edilir. XNNPACK ile açılamayan model CPU ile açılır; hata `CustomLogger` ile loglanır.

| | NanoDet | fast-plate-ocr v5 |
| --- | --- | --- |
| Girdi | `FLOAT[1, 3, H, W]`, BGR, mean/std ile normalize | `FLOAT[1, H, W, 3]`, RGB, ham 0–255 |
| Çıktı | `FLOAT[1, N, 33]`: skor + dört kenar için sekizer değer | `FLOAT[1, 10, 37]`: 10 karakter yeri, 37 sınıf |
| Çözüm | Stride `8, 16, 32, 64` merkezleri, en yüksek skorlu kutu | Her yerde en olası karakter, sondaki `_` atılır |
| Boyut | Modelden okunur, örneğin 256×256 veya 416×416 | Modelden okunur, örneğin 64×128 |
| Varsayılan | XNNPACK, 3 iş parçacığı | CPU, 2 iş parçacığı |

Kod yalnızca boyutları modelden öğrenir. Kanal sırası, normalize değerleri, stride'lar ve alfabe bu iki model ailesine özgü sabitlerdir. Başka ailede bir model dosyası desteklenmez ve çıktı biçimi ayrıca denetlenmez.

Normalizasyonun ayrıntısı: [NanoDet normalizasyon işlemi](./nanodet-normalizasyon-islemi.md).

## 7. Ayarlar

| `PlateRecognitionConfig` alanı | Varsayılan | Etkisi |
| --- | ---: | --- |
| `detectorConfig.confidenceThreshold` | `0.50` | Tespit eşiği |
| `ocrConfig.confidenceThreshold` | `0.90` | Bir okumanın geçerli sayılma eşiği (10 karakter yerinin ortalaması) |
| `minimumBoundingBoxWidthPx` × `minimumBoundingBoxHeightPx` | `32 × 8` | Okunacak en küçük kutu |
| `boundingBoxPaddingHorizontalRatio`, `boundingBoxPaddingVerticalRatio` | `0` | Okumadan önce kutuyu genişletme oranı. Yatay, telefon nasıl tutulursa tutulsun plakanın okunma yönüdür. |
| `requiredMatchingReads` | `2` | Aynı metnin gereken tekrar sayısı |
| `validationWindowSize` | `3` | Bakılan son geçerli okuma sayısı. İlk okumalar aynı olsa da sonuç için bu kadar okuma beklenir. |
| `lockAfterSuccessfulRead` | `true` | İlk plakadan sonra analizi durdurur |
| `modelSessionReleasePolicy` | `MANUAL` | Modellerin ne zaman bırakılacağı |

Geçersiz ayar, örneğin üç okumadan dört eşleşme istemek, `IllegalArgumentException` fırlatır.

Penceredeki her okuma kendi tam karesinin kopyasını saklar. Büyük pencere ve yüksek çözünürlük birlikte çok bellek kullanır: 1080p'de okuma başına yaklaşık 8 MB.

Boş, sonlu olmayan veya eşik altındaki okuma pencereye girmez ve pencereyi sıfırlamaz. Sonuç, pencere dolduğunda ve aynı metin yeterince tekrarlandığında üretilir. `confidence` bu metni destekleyen okumaların ortalamasıdır; `fullFrame` bunların en güvenlisinin karesidir.

## 8. Dosya haritası

`deveng-core`, `core.domain.camera`:

| Dosya | Sorumluluk |
| --- | --- |
| [CameraFrameAnalyzer.kt](../deveng-core/src/androidMain/kotlin/core/domain/camera/analysis/CameraFrameAnalyzer.kt), [AndroidCameraFrame.kt](../deveng-core/src/androidMain/kotlin/core/domain/camera/analysis/AndroidCameraFrame.kt) | Analizör sözleşmesi ve kamera karesi |
| [CameraFrameAnalyzerAdapter.kt](../deveng-core/src/androidMain/kotlin/core/domain/camera/analysis/CameraFrameAnalyzerAdapter.kt) | Kare kabulü, sıklık, kapanış |
| [CameraController.android.kt](../deveng-core/src/androidMain/kotlin/core/domain/camera/controller/CameraController.android.kt), [FrameAnalysisSettings.kt](../deveng-core/src/androidMain/kotlin/core/domain/camera/controller/FrameAnalysisSettings.kt) | Analizör kaydı ve ortak `ImageAnalysis` ayarları |

`deveng-plate-recognition`, `core.platerecognition`:

| Dosya veya klasör | Sorumluluk |
| --- | --- |
| [CameraControllerPlateRecognition.kt](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/CameraControllerPlateRecognition.kt), [PlateRecognitionHandle.kt](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/PlateRecognitionHandle.kt) | Uygulamanın kullandığı giriş |
| [PlateRecognitionConfig.kt](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/PlateRecognitionConfig.kt), [PlateRecognitionResult.kt](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/PlateRecognitionResult.kt) | Ayarlar ve sonuç |
| [PlateRecognitionAnalyzer.kt](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/PlateRecognitionAnalyzer.kt) | Tespit, okuma ve doğrulama sırası |
| [manager/](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/manager/) | Modellerin arka planda yüklenmesi ve paylaşılması |
| [engine/](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/engine/) | Detector ve OCR arayüzleri, modellerin sahipliği |
| [nanodet/](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/nanodet/) | Tespit modeli: ön işleme, çözme, koordinat eşleme |
| [ocr/](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/ocr/) | Okuma modeli: bölge okuma, ön işleme, çözme |
| [onnx/](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/onnx/) | İki modelin ortak ONNX Runtime katmanı |
| [validation/](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/validation/) | Kalite kapısı ve tekrar doğrulaması |
| [consumer-rules.pro](../deveng-plate-recognition/consumer-rules.pro) | Uygulamaya otomatik eklenen R8 kuralı |

## 9. Bilinen sınırlar

- **Dar kutu:** Detector kutusu plakanın kenarını keserse OCR yanlış metni yüksek güvenle okuyabilir. `boundingBoxPadding` oranları kutuyu genişletir; kalıcı iyileştirme model eğitimiyle ele alınacaktır.
- **QR ile birlikte kullanım:** Aynı kamerada desteklenmez (bölüm 4).
- **Platform:** iOS, masaüstü ve web desteği yoktur.

**E. B.**
