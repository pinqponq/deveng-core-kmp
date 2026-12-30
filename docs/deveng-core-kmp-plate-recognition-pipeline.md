# deveng-core-kmp Mevcut Plaka Okuma Pipeline'ı

> Durum: 30 Aralık 2026 itibarıyla `deveng-plate-recognition` modülündeki Android akışı
>
> Amaç: Kamera komponentini kullanan uygulamalara plaka okuma hizmeti sunmak

Bu doküman akışın özetidir. Sınıflar, yaşam döngüsü kuralları ve ayarların tamamı [çalışma zamanı dokümanındadır](./deveng-core-kmp-current-plate-recognition-runtime.md).

## 1. Sorumluluk paylaşımı

| Tüketici uygulama | Kütüphane |
| --- | --- |
| Detector ve OCR model dosyalarını `File` olarak sağlar. | Modelleri arka planda yükler, ısıtır ve ekranlar arasında yüklü tutar. |
| Kamera izni, ekran, model indirme ve özel depolamayı yönetir. | Kamera karelerini ve analiz sıklığını yönetir. |
| `onPlateRecognized` geldiğinde UI, API, kayıt, ses veya navigasyon kararını verir. | Plakayı bulur, okur ve tekrarlarla doğrular. |
| Ekran kapanırken `PlateRecognitionHandle` kaydını, işi bitince model yöneticisini kapatır. | Kapanışta süren çıkarımı bekler ve kaynakları bırakır. |

Uygulamanın aldığı hizmet şudur: "Kamera akışında doğrulanmış bir plaka okundu." Plaka okunduktan sonraki iş kararları kütüphanenin parçası değildir.

## 2. Mevcut akış

```text
CameraX ImageAnalysis (RGBA_8888, KEEP_ONLY_LATEST)
        |
        v
Kare kabulü
  - kare seçimi ve minimum aralık
  - aynı anda en fazla bir analiz
        |
        v
NanoDet plaka tespiti (en yüksek güvenli kutu)
        |
        v
Kamera karesindeki kutu + kalite kapısı
        |
        v
Plaka bölgesi + tam kare kopyası, kare kameraya geri verilir
        |
        v
fast-plate-ocr
        |
        v
Son 3 geçerli okumada 2 eşleşme
        |
        v
onPlateRecognized(PlateRecognitionResult)
```

Akışın önemli noktaları:

1. Analiz yavaşladığında eski kareler sıraya alınmaz; meşgulken gelen kare hemen bırakılır.
2. NanoDet kare başına tek plaka verir: güveni en yüksek olanı. Kutu kamera karesinin koordinatlarına taşınır, sonra güven ve en küçük boyut denetiminden geçer.
3. OCR küçültülmüş görüntüde değil, kamera karesindeki plaka bölgesinde çalışır. Bölge kamera açısına göre döndürülür ve OCR modelinin girdi boyutuna getirilir.
4. Yalnızca `%90` güven eşiğini geçen ve boş olmayan okumalar pencereye girer. Araya giren farklı veya düşük güvenli okuma pencereyi sıfırlamaz.
5. Sonuç; plaka metnini, eşleşen okumaların ortalama güvenini ve en güvenli okumanın tam karesini içerir.

## 3. 100 kare örneği

Aşağıdaki sayılar davranışı açıklamak için verilmiş temsili bir senaryodur. Gerçek sayılar cihaza, çözünürlüğe, modele ve analiz süresine göre değişir. Ayarlar varsayılandır (`analyzeEveryNthFrame = 1`, `minAnalysisIntervalMs = 0`).

| Aşama | Örnek sayı | Açıklama |
| --- | ---: | --- |
| Kamera callback'ine ulaşan kare | 100 | F1–F100 |
| Meşgul olduğu için bırakılan kare | 89 | Model çağrılmaz |
| NanoDet çağrısı | 11 | Her kabul edilen kare önce detector'a gider |
| Kalite kapısından geçen plaka | 4 | Diğerlerinde plaka yoktur veya kutu yetersizdir |
| OCR çağrısı | 4 | Yalnızca plaka bölgesi okunur |
| Eşiği geçen okuma | 3 | Bir okuma `%90` altında kalır ve pencereye girmez |
| Eşleşen okuma | 2 | Son üç geçerli okumada `34ABC123` iki kez okunur |
| `onPlateRecognized` çağrısı | 1 | Uygulamaya doğrulanmış sonuç iletilir |

`analyzeEveryNthFrame = 5` seçilirse 100 kareden yalnızca F1, F6, F11, …, F96 olmak üzere 20 kare analiz adayı olur. Minimum aralık ve tek analiz kuralı bu sayıyı daha da azaltabilir.

Varsayılan `lockAfterSuccessfulRead = true` ayarında ilk sonuçtan sonra yeni kare analiz edilmez. Sonraki plaka için kayıt yeniden yapılır. `false` ayarında her sonuçtan sonra pencere sıfırlanır ve okuma sürer.

## 4. Uygulamada kullanım

Model yöneticisi kamera ekranından uzun yaşayan bir ViewModel'de, örneğin activity'ninkinde durur. Kamera ekranının kendi ViewModel'inde tutulursa ekran kapanınca modeller de bırakılır.

```kotlin
class AppViewModel : ViewModel() {
    val modelManager = PlateRecognitionModelManager()

    fun prepareModels(detectorModelFile: File, ocrModelFile: File) {
        modelManager.prepareModels(PlateRecognitionModelSpec(detectorModelFile, ocrModelFile))
    }

    override fun onCleared() {
        modelManager.close()
    }
}
```

`modelManager.state` değeri `Ready` olduğunda, kamera ekranında:

```kotlin
DisposableEffect(controller) {
    val handle = controller.registerPlateRecognition(
        modelManager = modelManager,
        onPlateRecognized = { result ->
            // Kararı uygulama verir: UI güncelle, API çağır, kayıt yap, ses çal.
        },
        onError = { error ->
            // Bir kare okunamadı. Sonraki kareler analiz edilmeye devam eder.
        },
    )
    onDispose { handle.close() }
}
```

Callback sonucu:

```kotlin
data class PlateRecognitionResult(
    val plate: String,
    val confidence: Float,
    val fullFrame: CapturedCameraFrame? = null,
)
```

Kayıt ana iş parçacığında yapılır. `onPlateRecognized` ve `onError` arka plan iş parçacığında çağrılır. `fullFrame.bitmap` ilk okunduğunda oluşturulur ve callback bittikten sonra da kullanılabilir.

## 5. Örnek ekran

`sample/composeApp` içindeki **Open Plate Recognition Demo** ekranı iki model dosyasını seçtirir, yükler ve canlı kamerada okur. Plaka bulununca metni, güveni ve kareyi gösterir; **Scan again** kaydı yeniler.

## Kaynaklar

- [CameraControllerPlateRecognition.kt](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/CameraControllerPlateRecognition.kt)
- [PlateRecognitionModelManager.kt](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/manager/PlateRecognitionModelManager.kt)
- [PlateRecognitionAnalyzer.kt](../deveng-plate-recognition/src/androidMain/kotlin/core/platerecognition/PlateRecognitionAnalyzer.kt)
- [CameraFrameAnalyzerAdapter.kt](../deveng-core/src/androidMain/kotlin/core/domain/camera/analysis/CameraFrameAnalyzerAdapter.kt)
- [PlateRecognitionDemoScreen.kt](../sample/composeApp/src/androidMain/kotlin/global/deveng/core/PlateRecognitionDemoScreen.kt)

**E. B.**
