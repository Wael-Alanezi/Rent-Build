import { photoUrl } from '../api/vehicles.js'

export default function VehicleImage({ photoId, alt, className = 'vehicle-image' }) {
  if (!photoId) {
    return (
      <div className={`${className} vehicle-image-empty`} aria-label="No photo">
        <span>No photo yet</span>
      </div>
    )
  }
  return <img className={className} src={photoUrl(photoId)} alt={alt} loading="lazy" />
}
